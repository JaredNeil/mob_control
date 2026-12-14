package dev.zacru.mc.mobcontrol.client.mixin;

import dev.zacru.mc.mobcontrol.client.ClientPossessionState;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Disables vanilla's spectator post-effect shaders (such as the Creeper's green pixelated
 * overlay) while possessing a mob, including across F5 camera perspective toggles.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
  @Shadow
  public abstract void clearSpectatedEntityPostEffect();

  @Inject(method = "checkEntityPostEffect", at = @At("HEAD"), cancellable = true)
  private void mobcontrol$onCheckEntityPostEffect(Entity entity, CallbackInfo ci) {
    if (entity != null && ClientPossessionState.isPossessedEntity(entity)) {
      this.clearSpectatedEntityPostEffect();
      ci.cancel();
    }
  }
}
