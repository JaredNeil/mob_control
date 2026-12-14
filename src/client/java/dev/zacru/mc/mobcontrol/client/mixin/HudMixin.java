package dev.zacru.mc.mobcontrol.client.mixin;

import dev.zacru.mc.mobcontrol.client.ClientPossessionState;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Enables the vanilla first-person crosshair while possessing a mob in Spectator mode
 * to make aiming melee attacks and Creeper target-marking easier.
 */
@Mixin(Hud.class)
public class HudMixin {
  @Inject(method = "canRenderCrosshairForSpectator", at = @At("HEAD"), cancellable = true)
  private void mobcontrol$onCanRenderCrosshairForSpectator(
      HitResult hitResult, CallbackInfoReturnable<Boolean> cir) {
    if (ClientPossessionState.isPossessing()) {
      cir.setReturnValue(true);
    }
  }
}
