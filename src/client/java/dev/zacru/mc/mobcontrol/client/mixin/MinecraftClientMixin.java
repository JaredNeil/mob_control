package dev.zacru.mc.mobcontrol.client.mixin;

import dev.zacru.mc.mobcontrol.client.ClientPossessionState;
import dev.zacru.mc.mobcontrol.network.MobAttackPayload;
import dev.zacru.mc.mobcontrol.network.MobSecondaryActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Intercepts left-click and right-click inputs while possessing a mob so the server performs
 * the mob's attack or secondary ability instead of vanilla Spectator actions.
 */
@Mixin(Minecraft.class)
public class MinecraftClientMixin {
  @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
  private void mobcontrol$onStartAttack(CallbackInfoReturnable<Boolean> cir) {
    if (ClientPossessionState.isPossessing()) {
      ClientPlayNetworking.send(MobAttackPayload.INSTANCE);
      cir.setReturnValue(false);
    }
  }

  @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
  private void mobcontrol$onStartUseItem(CallbackInfo ci) {
    if (ClientPossessionState.isPossessing()) {
      ClientPlayNetworking.send(MobSecondaryActionPayload.INSTANCE);
      ci.cancel();
    }
  }
}
