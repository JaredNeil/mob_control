package dev.zacru.mc.mobcontrol;

import dev.zacru.mc.mobcontrol.network.MobAttackPayload;
import dev.zacru.mc.mobcontrol.network.MobLookPayload;
import dev.zacru.mc.mobcontrol.network.MobSecondaryActionPayload;
import dev.zacru.mc.mobcontrol.network.PossessionSyncPayload;
import dev.zacru.mc.mobcontrol.possession.PossessionManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MobControl implements ModInitializer {
  public static final String MOD_ID = "mob_control";
  public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

  @Override
  public void onInitialize() {
    PayloadTypeRegistry.clientboundPlay()
        .register(PossessionSyncPayload.TYPE, PossessionSyncPayload.STREAM_CODEC);
    PayloadTypeRegistry.serverboundPlay()
        .register(MobAttackPayload.TYPE, MobAttackPayload.STREAM_CODEC);
    PayloadTypeRegistry.serverboundPlay()
        .register(MobLookPayload.TYPE, MobLookPayload.STREAM_CODEC);
    PayloadTypeRegistry.serverboundPlay()
        .register(MobSecondaryActionPayload.TYPE, MobSecondaryActionPayload.STREAM_CODEC);

    ServerPlayNetworking.registerGlobalReceiver(
        MobAttackPayload.TYPE,
        (payload, context) ->
            context.server().execute(() -> PossessionManager.handleAttack(context.player())));
    ServerPlayNetworking.registerGlobalReceiver(
        MobSecondaryActionPayload.TYPE,
        (payload, context) ->
            context
                .server()
                .execute(() -> PossessionManager.handleSecondaryAction(context.player())));
    ServerPlayNetworking.registerGlobalReceiver(
        MobLookPayload.TYPE,
        (payload, context) ->
            context
                .server()
                .execute(
                    () ->
                        PossessionManager.updateLook(
                            context.player(), payload.yRot(), payload.xRot())));

    ServerTickEvents.END_SERVER_TICK.register(PossessionManager::onServerTick);
    ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> PossessionManager.onMobRemoved(entity));
    ServerPlayConnectionEvents.DISCONNECT.register(
        (handler, server) -> PossessionManager.unpossess(handler.player));
    ServerLifecycleEvents.SERVER_STOPPING.register(server -> PossessionManager.clearAll());

    LOGGER.info("Mob Control initialized");
  }

  public static Identifier id(String path) {
    return Identifier.fromNamespaceAndPath(MOD_ID, path);
  }
}
