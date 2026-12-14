package dev.zacru.mc.mobcontrol.network;

import dev.zacru.mc.mobcontrol.MobControl;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Syncs the entity ID of the mob currently possessed by the receiving player,
 * or {@link #UNPOSSESSED_ID} (-1) when possession ends.
 */
public record PossessionSyncPayload(int entityId) implements CustomPacketPayload {
  public static final int UNPOSSESSED_ID = -1;

  public static final Type<PossessionSyncPayload> TYPE =
      new Type<>(MobControl.id("possession_sync"));

  public static final StreamCodec<RegistryFriendlyByteBuf, PossessionSyncPayload> STREAM_CODEC =
      StreamCodec.composite(
          ByteBufCodecs.VAR_INT,
          PossessionSyncPayload::entityId,
          PossessionSyncPayload::new);

  @Override
  public Type<? extends CustomPacketPayload> type() {
    return TYPE;
  }
}
