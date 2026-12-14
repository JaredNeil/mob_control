package dev.zacru.mc.mobcontrol.client.mixin;

import dev.zacru.mc.mobcontrol.client.ClientPossessionState;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mirrors local player mouse look onto the possessed mob immediately so both
 * first-person and F5 third-person cameras rotate without server roundtrip lag.
 */
@Mixin(Entity.class)
public class ClientEntityTurnMixin {
  @Inject(method = "turn", at = @At("TAIL"))
  private void mobcontrol$onTurn(double yRotDelta, double xRotDelta, CallbackInfo ci) {
    Minecraft client = Minecraft.getInstance();
    if ((Object) this != client.player) {
      return;
    }

    Entity possessed = ClientPossessionState.getPossessedEntity(client);
    if (possessed == null || possessed == client.player) {
      return;
    }

    float yRot = client.player.getYRot();
    float xRot = client.player.getXRot();
    possessed.setYRot(yRot);
    possessed.setXRot(xRot);
    possessed.yRotO = client.player.yRotO;
    possessed.xRotO = client.player.xRotO;

    if (possessed instanceof LivingEntity living) {
      living.setYHeadRot(yRot);
      living.yHeadRotO = client.player.yHeadRotO;
    }
  }
}
