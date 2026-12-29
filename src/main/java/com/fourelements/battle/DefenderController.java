package com.fourelements.battle;

import com.fourelements.core.V3;
import net.minecraft.server.network.ServerPlayerEntity;

public final class DefenderController {
    private DefenderController() {}

    /** Keeps a fighter on their mark. Teleports only when forced or drifted, to avoid packet spam. */
    public static void hold(ServerPlayerEntity player, V3 target, float yaw, boolean force) {
        player.onLanding(); // the choreography must never cause fall damage
        if (force || Fighter.position(player).sub(target).length() > 0.15) {
            player.networkHandler.requestTeleport(target.x(), target.y(), target.z(), yaw, 0);
        }
    }
}
