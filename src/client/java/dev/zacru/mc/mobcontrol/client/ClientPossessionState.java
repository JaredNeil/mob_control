package dev.zacru.mc.mobcontrol.client;

import dev.zacru.mc.mobcontrol.network.PossessionSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Client-side mirror of whether the local player is currently possessing a mob.
 */
public final class ClientPossessionState {
  private static int possessedEntityId = PossessionSyncPayload.UNPOSSESSED_ID;

  private ClientPossessionState() {}

  public static void setPossessedEntityId(int entityId) {
    possessedEntityId = entityId;
  }

  public static boolean isPossessing() {
    return possessedEntityId != PossessionSyncPayload.UNPOSSESSED_ID;
  }

  public static boolean isPossessedEntity(Entity entity) {
    return isPossessing() && entity.getId() == possessedEntityId;
  }

  public static @Nullable Entity getPossessedEntity(Minecraft client) {
    if (!isPossessing() || client.level == null) {
      return null;
    }
    return client.level.getEntity(possessedEntityId);
  }

  public static void reset() {
    possessedEntityId = PossessionSyncPayload.UNPOSSESSED_ID;
  }
}
