package com.fourelements.effects;

import com.fourelements.core.BattleState;
import com.fourelements.core.Timeline;
import com.fourelements.core.V3;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Server half of the storm: cosmetic lightning at key moments. Rain and darkness are applied by each
 * client only, so the world's real weather is never touched and needs no restoring.
 */
public final class WeatherController {
    private WeatherController() {}

    public static void tick(ServerWorld world, Timeline t, int tick, V3 attacker, V3 defender, V3 landing) {
        if (tick == 2) ring(world, attacker, 3, 14);
        if (tick == t.start(BattleState.ELEMENTS_MANIFESTING)) ring(world, attacker, 2, 12);
        if (tick == t.start(BattleState.ATTACKER_HAND_SIGNS)) ring(world, attacker, 2, 9);
        if (tick == t.clapTick()) ring(world, defender, 2, 9);
        if (tick == t.waveTick()) ring(world, defender, 3, 11);
        if (tick == t.hitTick()) ring(world, landing, 4, 7);
    }

    private static void ring(ServerWorld world, V3 center, int count, double radius) {
        for (int i = 0; i < count; i++) {
            double a = world.getRandom().nextDouble() * Math.PI * 2;
            strike(world, center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius));
        }
    }

    private static void strike(ServerWorld world, V3 at) {
        LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.EVENT);
        if (bolt == null) return;
        // A real strike de-oxidises copper and powers rods even when cosmetic, so only touch
        // natural ground; anywhere else the bolt ends in mid-air.
        BlockPos below = BlockPos.ofFloored(at.x(), at.y() - 1, at.z());
        BlockState ground = world.getBlockState(below);
        double y = TerrainImpactManager.isNatural(ground) ? at.y() : at.y() + 12;
        bolt.refreshPositionAfterTeleport(new Vec3d(at.x(), y, at.z()));
        bolt.setCosmetic(true);
        world.spawnEntity(bolt);
    }
}
