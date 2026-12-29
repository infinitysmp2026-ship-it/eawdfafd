package com.fourelements.core;

import java.util.ArrayList;
import java.util.List;

/** Keyframed body animation for both fighters. */
public final class Poses {
    private Poses() {}

    private record Key(float tick, Pose pose) {}

    /** Both hands meeting in front of the chest. */
    private static Pose hands(float head, float pitch, float inward) {
        return new Pose(head, pitch, -inward, 0, pitch, inward, 0, 0, 0, 0, 0);
    }

    private static Pose arms(float head, float rp, float ry, float rr, float lp, float ly, float lr) {
        return new Pose(head, rp, ry, rr, lp, ly, lr, 0, 0, 0, 0);
    }

    private static final Pose CLASP = hands(-0.75f, -0.95f, 0.72f);
    private static final Pose EXTEND = arms(0, -1.55f, -0.2f, 0, -1.55f, 0.2f, 0);
    private static final Pose[] SIGNS = {
            arms(-0.1f, -2.3f, -0.55f, 0, -0.9f, 0.7f, 0),   // high-low seal
            arms(0.1f, -1.3f, 0.55f, 0, -1.3f, -0.55f, 0),   // open gate
            hands(0.25f, -1.5f, 0.75f),                      // point seal
            arms(0f, -0.9f, -0.75f, 0, -2.3f, 0.55f, 0),     // mirrored high-low
            arms(-0.35f, -2.8f, -0.35f, 0, -2.8f, 0.35f, 0), // crown
            hands(0.05f, -1.15f, 0.72f),                     // final seal
    };

    public static Pose attacker(Timeline t, float tick) {
        List<Key> keys = new ArrayList<>();
        int summon = t.start(BattleState.ATTACKER_SUMMONING);
        int signs = t.start(BattleState.ATTACKER_HAND_SIGNS);
        int launch = t.start(BattleState.ATTACK_LAUNCH);
        keys.add(new Key(summon, Pose.REST));
        keys.add(new Key(summon + 25, CLASP));
        keys.add(new Key(signs, CLASP));
        int step = t.duration(BattleState.ATTACKER_HAND_SIGNS) / SIGNS.length;
        for (int i = 0; i < SIGNS.length; i++) {
            keys.add(new Key(signs + i * step + 7, SIGNS[i]));
            keys.add(new Key(signs + (i + 1) * step - 1, SIGNS[i]));
        }
        keys.add(new Key(launch + 6, hands(0, -0.6f, 0.7f)));  // draw back
        keys.add(new Key(t.releaseTick(), EXTEND));
        keys.add(new Key(t.clapTick() + 20, EXTEND));
        keys.add(new Key(t.clapTick() + 50, Pose.REST));
        keys.add(new Key(t.waveTick(), Pose.REST));
        // brace as the wave arrives
        keys.add(new Key(t.hitTick(), arms(0.3f, -1.7f, -0.6f, 0, -1.7f, 0.6f, 0)));
        // thrown: tipping backwards with arms flung out
        keys.add(new Key(t.hitTick() + 8, new Pose(-0.5f, -2.4f, 0.3f, 0.7f, -2.4f, -0.3f, -0.7f,
                -0.6f, -0.3f, -1.15f, 0)));
        keys.add(new Key(t.landTick(), new Pose(-0.3f, -1.2f, 0, 0.9f, -1.2f, 0, -0.9f,
                -0.4f, -0.2f, -1.3f, 2)));
        // defeated kneel: right knee up front, left leg folded back, head bowed
        Pose kneel = new Pose(0.75f, -0.35f, -0.1f, 0.25f, -0.1f, 0.1f, -0.3f, -1.45f, 1.5f, 0.12f, 9);
        keys.add(new Key(t.landTick() + 22, kneel));
        keys.add(new Key(t.start(BattleState.FINISHING) + 10, kneel));
        keys.add(new Key(t.total, Pose.REST));
        return sample(keys, tick);
    }

    public static Pose defender(Timeline t, float tick) {
        List<Key> keys = new ArrayList<>();
        int clap = t.start(BattleState.DEFENDER_CLAP);
        int move = t.start(BattleState.DEFENDER_HAND_MOVEMENT);
        int wave = t.start(BattleState.SONIC_WAVE_RELEASE);
        Pose clapped = hands(0, -1.45f, 0.62f);
        Pose oneHand = arms(0, -1.4f, -0.1f, 0, 0.25f, 0, -0.25f);
        keys.add(new Key(clap - 6, Pose.REST));
        keys.add(new Key(clap + 4, arms(0, -1.5f, 0.75f, 0, -1.5f, -0.75f, 0))); // wide
        keys.add(new Key(t.clapTick(), clapped));                                   // strike
        keys.add(new Key(clap + 22, clapped));
        keys.add(new Key(clap + 45, arms(-0.2f, -0.5f, 0.2f, 1.0f, -0.5f, -0.2f, -1.0f)));
        keys.add(new Key(move - 8, arms(-0.2f, -0.5f, 0.2f, 1.0f, -0.5f, -0.2f, -1.0f)));
        keys.add(new Key(move, oneHand));
        int end = move + t.duration(BattleState.DEFENDER_HAND_MOVEMENT);
        keys.add(new Key(end, oneHand));
        keys.add(new Key(wave + 2, arms(0, -0.9f, 0.45f, 0, 0.45f, 0, -0.3f)));  // wind up
        Pose release = new Pose(0, -1.6f, -0.05f, 0, 0.6f, 0, -0.35f, -0.35f, 0.35f, 0.08f, 0.5f);
        keys.add(new Key(t.waveTick(), release));
        keys.add(new Key(t.hitTick() + 20, release));
        keys.add(new Key(t.hitTick() + 40, Pose.REST));
        Pose pose = sample(keys, tick);
        if (tick > move && tick < end) {
            float p = (tick - move) / (end - move);
            float phase = (float) (p * Math.PI * 4);
            float size = (float) Math.sin(Math.PI * p);
            pose = new Pose(pose.headPitch(),
                    pose.rightPitch() - (float) Math.sin(phase) * 0.75f * size,
                    pose.rightYaw() + (float) Math.cos(phase) * 0.7f * size,
                    pose.rightRoll(), pose.leftPitch(), pose.leftYaw(), pose.leftRoll(),
                    pose.rightLeg(), pose.leftLeg(), pose.lean(), pose.drop());
        }
        return pose;
    }

    private static Pose sample(List<Key> keys, float tick) {
        Key previous = keys.get(0);
        if (tick <= previous.tick()) return previous.pose();
        for (Key key : keys) {
            if (tick < key.tick()) {
                float span = key.tick() - previous.tick();
                float p = span <= 0 ? 1 : (tick - previous.tick()) / span;
                return previous.pose().lerp(key.pose(), (float) Choreography.smooth(p));
            }
            previous = key;
        }
        return previous.pose();
    }
}
