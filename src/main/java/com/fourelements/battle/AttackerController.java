package com.fourelements.battle;

import com.fourelements.core.Choreography;
import com.fourelements.core.Timeline;
import com.fourelements.core.V3;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;

/** Holds the attacker in place, then drives the knockback along a collision-checked path. */
public final class AttackerController {
    private AttackerController() {}

    /** Walks away from the defender until a wall or ledge, following ground up 1 or down 2 blocks. */
    public static V3 findLanding(ServerWorld world, ServerPlayerEntity player, V3 start, V3 defender, int distance) {
        V3 away = start.sub(defender).flatDirection();
        V3 best = start;
        for (double d = 0.25; d <= distance; d += 0.25) {
            V3 step = start.add(away.mul(d));
            V3 found = null;
            for (int dy : new int[]{0, -1, 1, -2}) {
                V3 candidate = new V3(step.x(), Math.floor(best.y() + 0.01) + dy, step.z());
                if (fits(world, player, candidate) && !fits(world, player, candidate.add(0, -0.6, 0))) {
                    found = candidate;
                    break;
                }
            }
            if (found == null) break;
            best = found;
        }
        return best;
    }

    private static boolean fits(ServerWorld world, ServerPlayerEntity player, V3 feet) {
        Box box = new Box(feet.x() - 0.3, feet.y() + 0.001, feet.z() - 0.3,
                feet.x() + 0.3, feet.y() + 1.8, feet.z() + 0.3);
        return world.isSpaceEmpty(player, box);
    }

    public static void tick(ServerPlayerEntity player, Timeline t, int tick, V3 start, V3 defender,
                            V3 landing, double sink) {
        V3 target = Choreography.attackerFeet(t, tick, start, landing, sink);
        boolean flying = tick >= t.hitTick() && tick <= t.landTick() + 5;
        DefenderController.hold(player, target, Choreography.yawTowards(start, defender), flying || tick == 0);
    }
}
