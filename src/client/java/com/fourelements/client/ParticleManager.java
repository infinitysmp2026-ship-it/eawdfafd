package com.fourelements.client;

import com.fourelements.core.V3;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.random.Random;

/** Particle primitives with a hard per-tick budget. */
final class ParticleManager {
    static final int FIRE = 0, WATER = 1, AIR = 2, EARTH = 3;
    private static final int[][] COLORS = {
            {0xFF5A14, 0xFFC21A, 0xD91E0B},
            {0x1248D6, 0x19D7E8, 0x3AA0FF},
            {0xF4FFFF, 0xB8ECFF, 0x9FD4F0},
            {0x6B4A2B, 0x4A4A4A, 0x4E7A32, 0xC9A227},
    };

    private final double density;
    private final Random random = Random.create();
    private ClientWorld world;
    private int budget;

    ParticleManager(double density) {
        this.density = density;
    }

    void begin(ClientWorld world) {
        this.world = world;
        this.budget = (int) (900 * density);
    }

    double jitter(double size) {
        return (random.nextDouble() - 0.5) * 2 * size;
    }

    void add(ParticleEffect effect, V3 p, double spread, V3 velocity) {
        if (budget <= 0) return;
        if (density < 1 && random.nextDouble() > density) return;
        budget--;
        world.addParticleClient(effect, true, false,
                p.x() + jitter(spread), p.y() + jitter(spread), p.z() + jitter(spread),
                velocity.x(), velocity.y(), velocity.z());
    }

    void add(ParticleEffect effect, V3 p, double spread) {
        add(effect, p, spread, new V3(0, 0, 0));
    }

    void dust(int element, V3 p, double spread, float scale) {
        int[] palette = COLORS[element];
        add(new DustParticleEffect(palette[random.nextInt(palette.length)], scale), p, spread);
    }

    void color(int rgb, V3 p, double spread, float scale) {
        add(new DustParticleEffect(rgb, scale), p, spread);
    }

    void rubble(V3 p, double spread, V3 velocity) {
        add(new BlockStateParticleEffect(ParticleTypes.BLOCK,
                (random.nextBoolean() ? Blocks.STONE : Blocks.DIRT).getDefaultState()), p, spread, velocity);
    }

    /** One element's own particle identity. */
    void element(int element, V3 p, double size, int tick) {
        for (int i = 0; i < 3; i++) dust(element, p, size, 1.5f);
        switch (element) {
            case FIRE -> {
                add(ParticleTypes.FLAME, p, size, new V3(jitter(0.02), 0.04, jitter(0.02)));
                add(ParticleTypes.SMALL_FLAME, p, size * 2);
                if (tick % 6 == 0) add(ParticleTypes.LAVA, p, size);
            }
            case WATER -> {
                add(ParticleTypes.SPLASH, p, size);
                add(ParticleTypes.FALLING_WATER, p, size * 1.5);
                if (tick % 3 == 0) add(ParticleTypes.BUBBLE_POP, p, size);
            }
            case AIR -> {
                add(ParticleTypes.END_ROD, p, size, new V3(jitter(0.05), jitter(0.05), jitter(0.05)));
                add(ParticleTypes.CLOUD, p, size * 0.5);
                if (tick % 8 == 0) add(ParticleTypes.SMALL_GUST, p, size);
            }
            default -> {
                rubble(p, size, new V3(0, 0.05, 0));
                rubble(p, size * 1.5, new V3(jitter(0.1), 0.02, jitter(0.1)));
                if (tick % 4 == 0) add(ParticleTypes.POOF, p, size);
            }
        }
    }

    /** A ring lying in the plane spanned by the two unit vectors. */
    void ring(ParticleEffect effect, V3 center, V3 axisA, V3 axisB, double radius, int points, double phase) {
        for (int i = 0; i < points; i++) {
            double a = phase + i * Math.PI * 2 / points;
            add(effect, center.add(axisA.mul(Math.cos(a) * radius)).add(axisB.mul(Math.sin(a) * radius)), 0.02);
        }
    }
}
