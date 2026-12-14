package dev.zacru.mc.mobcontrol.possession;

import dev.zacru.mc.mobcontrol.network.PossessionSyncPayload;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side coordinator for Spectator-to-Mob possession.
 *
 * <p>Players remain in Spectator mode and attach their camera to the live mob entity while
 * forwarding movement, look, and attack inputs directly to it.
 */
public final class PossessionManager {
  private static final double MELEE_REACH = 3.0;
  private static final double CREEPER_TARGET_REACH = 24.0;
  // Matches vanilla MeleeAttackGoal / ZombieAttackGoal attack interval (20 ticks = 1.0s).
  private static final int ATTACK_COOLDOWN_TICKS = 20;
  private static final int POUNCE_COOLDOWN_TICKS = 20;

  private record LookAngles(float yRot, float xRot) {}

  private static final Map<UUID, Mob> PLAYER_TO_MOB = new ConcurrentHashMap<>();
  private static final Map<UUID, ServerPlayer> MOB_TO_PLAYER = new ConcurrentHashMap<>();
  private static final Map<UUID, LookAngles> PLAYER_LOOK = new ConcurrentHashMap<>();
  private static final Map<UUID, Long> LAST_ATTACK_TICK = new ConcurrentHashMap<>();
  private static final Map<UUID, Long> LAST_POUNCE_TICK = new ConcurrentHashMap<>();

  private PossessionManager() {}

  public static boolean canPossess(ServerPlayer player, Entity target) {
    return player.isSpectator()
        && (target instanceof Zombie || target instanceof Creeper || target instanceof Spider)
        && target.isAlive()
        && !isPossessed(target);
  }

  public static boolean isPossessing(ServerPlayer player) {
    return PLAYER_TO_MOB.containsKey(player.getUUID());
  }

  public static boolean isPossessed(Entity entity) {
    return MOB_TO_PLAYER.containsKey(entity.getUUID());
  }

  public static ServerPlayer getPossessor(Mob mob) {
    return MOB_TO_PLAYER.get(mob.getUUID());
  }

  public static boolean possess(ServerPlayer player, Mob mob) {
    if (!canPossess(player, mob)) {
      return false;
    }

    if (isPossessing(player)) {
      unpossess(player);
    }

    PLAYER_TO_MOB.put(player.getUUID(), mob);
    MOB_TO_PLAYER.put(mob.getUUID(), player);
    PLAYER_LOOK.put(player.getUUID(), new LookAngles(mob.getYRot(), mob.getXRot()));

    // Clear existing AI state so the mob doesn't keep following an old path or target.
    mob.setTarget(null);
    mob.getNavigation().stop();
    mob.setZza(0.0f);
    mob.setXxa(0.0f);
    mob.setJumping(false);
    mob.setDeltaMovement(0.0, mob.getDeltaMovement().y, 0.0);

    // Sync initial orientation so camera and mob align immediately.
    player.setYRot(mob.getYRot());
    player.setXRot(mob.getXRot());
    player.setCamera(mob);

    ServerPlayNetworking.send(player, new PossessionSyncPayload(mob.getId()));
    return true;
  }

  public static void unpossess(ServerPlayer player) {
    Mob mob = PLAYER_TO_MOB.remove(player.getUUID());
    PLAYER_LOOK.remove(player.getUUID());
    LAST_ATTACK_TICK.remove(player.getUUID());
    LAST_POUNCE_TICK.remove(player.getUUID());
    if (mob == null) {
      return;
    }

    MOB_TO_PLAYER.remove(mob.getUUID());
    clearMobInputs(mob);

    if (player.getCamera() != player) {
      player.setCamera(player);
    }

    if (player.connection != null) {
      ServerPlayNetworking.send(player, new PossessionSyncPayload(PossessionSyncPayload.UNPOSSESSED_ID));
    }
  }

  public static void onMobRemoved(Entity entity) {
    ServerPlayer player = MOB_TO_PLAYER.get(entity.getUUID());
    if (player != null) {
      unpossess(player);
    }
  }

  public static void onServerTick(MinecraftServer server) {
    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
      Mob mob = PLAYER_TO_MOB.get(player.getUUID());
      if (mob == null) {
        continue;
      }

      // Vanilla Shift dismount resets camera back to the player; mirror that as unpossess.
      if (!player.isSpectator()
          || !mob.isAlive()
          || mob.isRemoved()
          || mob.level() != player.level()
          || player.getCamera() != mob) {
        unpossess(player);
      }
    }
  }

  public static void updateLook(ServerPlayer player, float yRot, float xRot) {
    if (isPossessing(player)) {
      PLAYER_LOOK.put(player.getUUID(), new LookAngles(yRot, xRot));
    }
  }

  /**
   * Applies the possessing player's movement and look inputs directly to the mob during its AI step.
   */
  public static void applyPossessorInputs(Mob mob) {
    ServerPlayer player = MOB_TO_PLAYER.get(mob.getUUID());
    if (player == null) {
      return;
    }

    Input input = player.getLastClientInput();
    float forward = (input.forward() ? 1.0f : 0.0f) - (input.backward() ? 1.0f : 0.0f);
    float strafe = (input.left() ? 1.0f : 0.0f) - (input.right() ? 1.0f : 0.0f);

    LookAngles look = PLAYER_LOOK.getOrDefault(player.getUUID(), new LookAngles(mob.getYRot(), mob.getXRot()));
    mob.setYRot(look.yRot());
    mob.setYHeadRot(look.yRot());
    mob.setXRot(look.xRot());

    float attrSpeed = (float) mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
    if (mob instanceof Spider) {
      attrSpeed *= input.sprint() ? 1.2f : 1.0f;
    }

    float len = (float) Math.hypot(strafe, forward);
    if (len > 1.0f) {
      strafe /= len;
      forward /= len;
    }

    // Mob.setSpeed(s) also sets zza = s, so call setSpeed before setZza/setXxa
    // and scale both axes by attrSpeed to match native MoveControl ground speed.
    if (len > 0.0f) {
      mob.setSpeed(attrSpeed);
      mob.setZza(forward * attrSpeed);
      mob.setXxa(strafe * attrSpeed);
    } else {
      mob.setSpeed(0.0f);
      mob.setZza(0.0f);
      mob.setXxa(0.0f);
    }

    // Spiders do not jump on command; they climb walls automatically via horizontal collision.
    mob.setJumping(!(mob instanceof Spider) && input.jump());
    mob.setSprinting(false);
  }

  /**
   * Lets a possessed Creeper continue acquiring hostile targets and swelling/exploding
   * autonomously via {@link SwellGoal} without letting movement/look goals hijack player control.
   */
  public static void tickCreeperAutoExplode(Creeper creeper, GoalSelector targetSelector) {
    creeper.getSensing().tick();

    LivingEntity currentTarget = creeper.getTarget();
    if (currentTarget != null && (!currentTarget.isAlive() || currentTarget.isRemoved())) {
      creeper.setTarget(null);
      currentTarget = null;
    }

    // Preserve a player-marked target; otherwise let vanilla targetSelector acquire hostile targets.
    if (currentTarget == null) {
      if ((creeper.tickCount + creeper.getId()) % 2 == 0 || creeper.tickCount <= 1) {
        targetSelector.tick();
      } else {
        targetSelector.tickRunningGoals(false);
      }
    }

    for (WrappedGoal wrapped : creeper.getGoalSelector().getAvailableGoals()) {
      if (wrapped.getGoal() instanceof SwellGoal) {
        if (!wrapped.isRunning()) {
          if (wrapped.canUse()) {
            wrapped.start();
          }
        } else if (!wrapped.canContinueToUse()) {
          wrapped.stop();
        } else {
          wrapped.tick();
        }
      }
    }
  }

  public static void handleAttack(ServerPlayer player) {
    Mob mob = PLAYER_TO_MOB.get(player.getUUID());
    if (mob == null || !player.isSpectator() || !mob.isAlive()) {
      return;
    }

    if (!(mob.level() instanceof ServerLevel serverLevel)) {
      return;
    }

    if (mob instanceof Creeper creeper) {
      handleCreeperMarkTarget(player, creeper);
      return;
    }

    long gameTime = serverLevel.getGameTime();
    Long lastAttack = LAST_ATTACK_TICK.get(player.getUUID());
    if (lastAttack != null && (gameTime - lastAttack) < ATTACK_COOLDOWN_TICKS) {
      return;
    }
    LAST_ATTACK_TICK.put(player.getUUID(), gameTime);

    mob.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);

    EntityHitResult hit =
        raycastEntity(
            mob,
            MELEE_REACH,
            target -> target != mob && target.isPickable() && target.isAlive() && !target.isSpectator());

    if (hit != null) {
      mob.doHurtTarget(serverLevel, hit.getEntity());
    }
  }

  public static void handleSecondaryAction(ServerPlayer player) {
    Mob mob = PLAYER_TO_MOB.get(player.getUUID());
    if (mob == null || !player.isSpectator() || !mob.isAlive()) {
      return;
    }

    if (mob instanceof Spider spider) {
      handleSpiderPounce(player, spider);
    }
  }

  private static void handleSpiderPounce(ServerPlayer player, Spider spider) {
    if (!spider.onGround() || !(spider.level() instanceof ServerLevel serverLevel)) {
      return;
    }

    long gameTime = serverLevel.getGameTime();
    Long lastPounce = LAST_POUNCE_TICK.get(player.getUUID());
    if (lastPounce != null && (gameTime - lastPounce) < POUNCE_COOLDOWN_TICKS) {
      return;
    }
    LAST_POUNCE_TICK.put(player.getUUID(), gameTime);

    // Matches vanilla LeapAtTargetGoal(spider, 0.4f) velocity along the Spider's horizontal look.
    Vec3 currentVel = spider.getDeltaMovement();
    Vec3 look = spider.getLookAngle();
    Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
    if (horizontal.lengthSqr() > 1.0E-7) {
      horizontal = horizontal.normalize().scale(0.4).add(currentVel.scale(0.2));
    } else {
      horizontal = Vec3.ZERO;
    }

    spider.setDeltaMovement(horizontal.x, 0.4, horizontal.z);
    spider.needsSync = true;
  }

  private static void handleCreeperMarkTarget(ServerPlayer player, Creeper creeper) {
    EntityHitResult hit =
        raycastEntity(
            creeper,
            CREEPER_TARGET_REACH,
            target ->
                target != creeper
                    && target instanceof LivingEntity living
                    && living.isAlive()
                    && target.isPickable()
                    && creeper.canAttack(living));

    if (hit != null && hit.getEntity() instanceof LivingEntity target) {
      creeper.setTarget(target);
      if (creeper.getTarget() == target) {
        player.sendOverlayMessage(
            Component.literal("Hostile target: ").append(target.getDisplayName()));
      }
    }
  }

  private static EntityHitResult raycastEntity(
      Mob mob, double reach, Predicate<Entity> filter) {
    Vec3 eyePos = mob.getEyePosition();
    Vec3 lookVec = mob.getLookAngle();
    Vec3 endPos = eyePos.add(lookVec.scale(reach));

    HitResult blockHit =
        mob.level()
            .clip(
                new ClipContext(
                    eyePos, endPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
    double maxDistSqr = reach * reach;
    if (blockHit.getType() != HitResult.Type.MISS) {
      endPos = blockHit.getLocation();
      maxDistSqr = eyePos.distanceToSqr(endPos);
    }

    AABB searchBox = mob.getBoundingBox().expandTowards(lookVec.scale(reach)).inflate(1.0);
    return ProjectileUtil.getEntityHitResult(mob, eyePos, endPos, searchBox, filter, maxDistSqr);
  }

  public static void clearAll() {
    PLAYER_TO_MOB.clear();
    MOB_TO_PLAYER.clear();
    PLAYER_LOOK.clear();
    LAST_ATTACK_TICK.clear();
    LAST_POUNCE_TICK.clear();
  }

  /**
   * Matches {@link LivingEntity#tickHeadTurn(float)} so the possessed mob's body turns toward
   * its strafe/movement direction instead of staying locked to head yaw by {@code BodyRotationControl}.
   */
  public static void applyLivingHeadTurn(LivingEntity entity, float targetBodyRot) {
    float diff = Mth.wrapDegrees(targetBodyRot - entity.yBodyRot);
    entity.yBodyRot += diff * 0.3f;

    float headDiff = Mth.wrapDegrees(entity.getYRot() - entity.yBodyRot);
    float maxHeadOffset = 50.0f;
    if (Math.abs(headDiff) > maxHeadOffset) {
      entity.yBodyRot = entity.getYRot() - Math.clamp(headDiff, -maxHeadOffset, maxHeadOffset);
    }
  }

  private static void clearMobInputs(Mob mob) {
    mob.setZza(0.0f);
    mob.setXxa(0.0f);
    mob.setJumping(false);
    mob.setSprinting(false);
  }
}
