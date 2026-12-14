package dev.zacru.mc.mobcontrol.client.mixin;

import dev.zacru.mc.mobcontrol.client.ClientPossessionState;
import dev.zacru.mc.mobcontrol.possession.PossessionManager;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mirrors player-style body rotation on the client for the possessed mob so strafing
 * and diagonal movement angle the mob's body naturally instead of locking it to head yaw.
 */
@Mixin(Mob.class)
public class ClientMobHeadTurnMixin {
  @Inject(method = "tickHeadTurn", at = @At("HEAD"), cancellable = true)
  private void mobcontrol$onClientTickHeadTurn(float targetBodyRot, CallbackInfo ci) {
    Mob self = (Mob) (Object) this;
    if (self.level().isClientSide() && ClientPossessionState.isPossessedEntity(self)) {
      PossessionManager.applyLivingHeadTurn(self, targetBodyRot);
      ci.cancel();
    }
  }
}
