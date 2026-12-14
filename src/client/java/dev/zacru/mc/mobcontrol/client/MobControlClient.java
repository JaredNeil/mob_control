package dev.zacru.mc.mobcontrol.client;

import dev.zacru.mc.mobcontrol.network.MobLookPayload;
import dev.zacru.mc.mobcontrol.network.PossessionSyncPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.entity.Entity;

public class MobControlClient implements ClientModInitializer {
  @Override
  public void onInitializeClient() {
    ClientPlayNetworking.registerGlobalReceiver(
        PossessionSyncPayload.TYPE,
        (payload, context) ->
            context
                .client()
                .execute(
                    () -> {
                      ClientPossessionState.setPossessedEntityId(payload.entityId());
                      var client = context.client();
                      Entity possessed = ClientPossessionState.getPossessedEntity(client);
                      if (possessed != null && client.player != null) {
                        client.gameRenderer.clearSpectatedEntityPostEffect();
                        client.player.setYRot(possessed.getYRot());
                        client.player.setXRot(possessed.getXRot());
                        client.player.yRotO = possessed.getYRot();
                        client.player.xRotO = possessed.getXRot();
                      }
                    }));

    ClientTickEvents.END_CLIENT_TICK.register(
        client -> {
          if (ClientPossessionState.isPossessing() && client.player != null) {
            ClientPlayNetworking.send(
                new MobLookPayload(client.player.getYRot(), client.player.getXRot()));
          }
        });

    ClientPlayConnectionEvents.DISCONNECT.register(
        (handler, client) -> ClientPossessionState.reset());
  }
}
