package com.fourelements.battle;

import com.fourelements.core.V3;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

/** A selected participant. Looked up by UUID every time, because respawning replaces the entity. */
public record Fighter(UUID uuid, String name) {
    public static Fighter of(ServerPlayerEntity player) {
        return new Fighter(player.getUuid(), player.getName().getString());
    }

    public ServerPlayerEntity find(MinecraftServer server) {
        return server.getPlayerManager().getPlayer(uuid);
    }

    public static V3 position(ServerPlayerEntity player) {
        Vec3d p = player.getEntityPos();
        return new V3(p.x, p.y, p.z);
    }
}
