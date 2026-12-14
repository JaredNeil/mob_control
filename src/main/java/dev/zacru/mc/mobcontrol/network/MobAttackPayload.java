package dev.zacru.mc.mobcontrol.network;

import dev.zacru.mc.mobcontrol.MobControl;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sent from client to server when a player possessing a mob triggers an attack (left-click).
 */
public record MobAttackPayload() implements CustomPacketPayload {
  public static final MobAttackPayload INSTANCE = new MobAttackPayload();

  public static final Type<MobAttackPayload> TYPE =
      new Type<>(MobControl.id("mob_attack"));

  public static final StreamCodec<RegistryFriendlyByteBuf, MobAttackPayload> STREAM_CODEC =
      StreamCodec.unit(INSTANCE);

  @Override
  public Type<? extends CustomPacketPayload> type() {
    return TYPE;
  }
}
