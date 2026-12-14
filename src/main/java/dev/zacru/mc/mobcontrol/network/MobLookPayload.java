package dev.zacru.mc.mobcontrol.network;

import dev.zacru.mc.mobcontrol.MobControl;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sent from client to server each tick while possessing a mob so the server
 * has the player's true mouse yaw/pitch without being overwritten by Spectator camera snapping.
 */
public record MobLookPayload(float yRot, float xRot) implements CustomPacketPayload {
  public static final Type<MobLookPayload> TYPE = new Type<>(MobControl.id("mob_look"));

  public static final StreamCodec<RegistryFriendlyByteBuf, MobLookPayload> STREAM_CODEC =
      StreamCodec.composite(
          ByteBufCodecs.FLOAT,
          MobLookPayload::yRot,
          ByteBufCodecs.FLOAT,
          MobLookPayload::xRot,
          MobLookPayload::new);

  @Override
  public Type<? extends CustomPacketPayload> type() {
    return TYPE;
  }
}
