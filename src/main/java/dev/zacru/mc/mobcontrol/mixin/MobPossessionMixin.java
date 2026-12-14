package dev.zacru.mc.mobcontrol.mixin;

import dev.zacru.mc.mobcontrol.possession.PossessionManager;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Suppresses autonomous AI and despawning while a mob is possessed by a Spectator,
 * driving its movement and look directly from the possessor's inputs.
 */
@Mixin(Mob.class)
public class MobPossessionMixin {
  @Shadow @Final protected GoalSelector targetSelector;

  @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
  private void mobcontrol$onServerAiStep(CallbackInfo ci) {
    Mob self = (Mob) (Object) this;
    if (PossessionManager.isPossessed(self)) {
      if (self instanceof Creeper creeper) {
        PossessionManager.tickCreeperAutoExplode(creeper, this.targetSelector);
      }
      PossessionManager.applyPossessorInputs(self);
      ci.cancel();
    }
  }

  @Inject(method = "checkDespawn", at = @At("HEAD"), cancellable = true)
  private void mobcontrol$onCheckDespawn(CallbackInfo ci) {
    Mob self = (Mob) (Object) this;
    if (PossessionManager.isPossessed(self)) {
      ci.cancel();
    }
  }

  @Inject(method = "tickHeadTurn", at = @At("HEAD"), cancellable = true)
  private void mobcontrol$onTickHeadTurn(float targetBodyRot, CallbackInfo ci) {
    Mob self = (Mob) (Object) this;
    if (!self.level().isClientSide() && PossessionManager.isPossessed(self)) {
      PossessionManager.applyLivingHeadTurn(self, targetBodyRot);
      ci.cancel();
    }
  }
}
