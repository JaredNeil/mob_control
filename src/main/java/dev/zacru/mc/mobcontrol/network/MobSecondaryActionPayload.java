package dev.zacru.mc.mobcontrol.network;

import dev.zacru.mc.mobcontrol.MobControl;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sent from client to server when a player possessing a mob presses right-click (secondary action),
 * e.g. triggering a Spider's pounce ability.
 */
public record MobSecondaryActionPayload() implements CustomPacketPayload {
  public static final MobSecondaryActionPayload INSTANCE = new MobSecondaryActionPayload();

  public static final Type<MobSecondaryActionPayload> TYPE =
      new Type<>(MobControl.id("mob_secondary_action"));

  public static final StreamCodec<RegistryFriendlyByteBuf, MobSecondaryActionPayload> STREAM_CODEC =
      StreamCodec.unit(INSTANCE);

  @Override
  public Type<? extends CustomPacketPayload> type() {
    return TYPE;
  }
}
