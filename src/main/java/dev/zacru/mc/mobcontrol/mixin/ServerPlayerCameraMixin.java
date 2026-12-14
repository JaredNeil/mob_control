package dev.zacru.mc.mobcontrol.mixin;

import dev.zacru.mc.mobcontrol.possession.PossessionManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts Spectator camera attachment so left-clicking a Zombie starts possession
 * and detaching the camera cleanly ends possession.
 */
@Mixin(ServerPlayer.class)
public class ServerPlayerCameraMixin {
  @Inject(method = "setCamera", at = @At("HEAD"), cancellable = true)
  private void mobcontrol$onSetCamera(Entity entityToSpectate, CallbackInfo ci) {
    ServerPlayer self = (ServerPlayer) (Object) this;

    if (entityToSpectate instanceof Zombie zombie && PossessionManager.canPossess(self, zombie)) {
      PossessionManager.possess(self, zombie);
      ci.cancel();
      return;
    }

    if ((entityToSpectate == null || entityToSpectate == self)
        && PossessionManager.isPossessing(self)) {
      PossessionManager.unpossess(self);
    }
  }
}
