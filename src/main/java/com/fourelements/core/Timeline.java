package com.fourelements.core;

import java.util.EnumMap;
import java.util.Map;

/** Maps a battle tick (20 per second) to a state. Only the Sonic Wave length depends on distance. */
public final class Timeline {
    /** Blocks per tick travelled by the Sonic Wave front. */
    public static final double WAVE_SPEED = 1.2;
    /** Ticks after ATTACK_LAUNCH begins at which the projectile leaves the hands. */
    public static final int RELEASE_DELAY = 14;
    /** Ticks after DEFENDER_CLAP begins at which the hands meet. */
    public static final int CLAP_DELAY = 8;
    /** Ticks after SONIC_WAVE_RELEASE begins at which the wave leaves the hand. */
    public static final int WAVE_DELAY = 6;
    /** Ticks after ATTACKER_IMPACT begins at which the attacker lands and the crater opens. */
    public static final int LAND_DELAY = 16;

    private final Map<BattleState, Integer> starts = new EnumMap<>(BattleState.class);
    private final Map<BattleState, Integer> durations = new EnumMap<>(BattleState.class);
    public final int waveTicks;
    public final int total;

    public Timeline(int waveTicks) {
        this.waveTicks = waveTicks;
        int tick = 0;
        for (BattleState state : BattleState.values()) {
            if (state == BattleState.IDLE) continue;
            int length = switch (state) {
                case INITIALIZING -> 10;
                case STORM_STARTING -> 50;
                case ATTACKER_SUMMONING -> 40;
                case ELEMENTS_MANIFESTING -> 100;
                case ATTACKER_HAND_SIGNS -> 100;
                case ATTACK_LAUNCH -> 50;
                case DEFENDER_CLAP -> 22;
                case DEFENDER_SUMMONING -> 60;
                case DEFENDER_HAND_MOVEMENT -> 60;
                case SONIC_WAVE_RELEASE -> WAVE_DELAY + waveTicks;
                case ATTACKER_IMPACT -> 30;
                case DEFEATED_POSE -> 100;
                case FINISHING -> 40;
                default -> throw new IllegalStateException(state.name());
            };
            starts.put(state, tick);
            durations.put(state, length);
            tick += length;
        }
        total = tick;
    }

    public static Timeline forDistance(double distance) {
        return new Timeline(Math.max(4, (int) Math.ceil(distance / WAVE_SPEED)));
    }

    public int start(BattleState state) { return starts.get(state); }

    public int duration(BattleState state) { return durations.get(state); }

    public BattleState stateAt(int tick) {
        if (tick < 0 || tick >= total) return BattleState.IDLE;
        BattleState result = BattleState.INITIALIZING;
        for (Map.Entry<BattleState, Integer> entry : starts.entrySet()) {
            if (tick >= entry.getValue()) result = entry.getKey();
        }
        return result;
    }

    /** Projectile leaves the attacker's hands. */
    public int releaseTick() { return start(BattleState.ATTACK_LAUNCH) + RELEASE_DELAY; }

    /** Projectile bursts against the defender's aura. */
    public int blockedTick() { return start(BattleState.DEFENDER_SUMMONING); }

    public int clapTick() { return start(BattleState.DEFENDER_CLAP) + CLAP_DELAY; }

    public int waveTick() { return start(BattleState.SONIC_WAVE_RELEASE) + WAVE_DELAY; }

    public int hitTick() { return start(BattleState.ATTACKER_IMPACT); }

    public int landTick() { return hitTick() + LAND_DELAY; }
}
