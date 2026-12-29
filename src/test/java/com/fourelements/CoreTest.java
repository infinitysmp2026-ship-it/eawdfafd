package com.fourelements;

import com.fourelements.core.*;

/** Dependency-free tests for the Minecraft-independent logic. Run: gradle coreTest */
public final class CoreTest {
    private static int checks;

    private static void check(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }

    private static double dist(V3 a, V3 b) { return a.sub(b).length(); }

    private static float maxDelta(Pose a, Pose b) {
        float[] x = values(a), y = values(b);
        float max = 0;
        for (int i = 0; i < 10; i++) max = Math.max(max, Math.abs(x[i] - y[i]));
        return max;
    }

    private static float[] values(Pose p) {
        return new float[]{p.headPitch(), p.rightPitch(), p.rightYaw(), p.rightRoll(), p.leftPitch(),
                p.leftYaw(), p.leftRoll(), p.rightLeg(), p.leftLeg(), p.lean()};
    }

    public static void main(String[] args) {
        for (BattleState a : BattleState.values()) {
            for (BattleState b : BattleState.values()) {
                check(a.canMoveTo(b) == (b == BattleState.IDLE || b == a.next()), "transition " + a + "->" + b);
            }
        }

        for (double distance : new double[]{6, 12.5, 30, 48}) {
            Timeline t = Timeline.forDistance(distance);
            BattleState previous = BattleState.INITIALIZING;
            int transitions = 0;
            for (int tick = 0; tick < t.total; tick++) {
                BattleState state = t.stateAt(tick);
                if (state != previous) {
                    check(previous.canMoveTo(state), "skipped a state at " + tick);
                    previous = state;
                    transitions++;
                }
            }
            check(transitions == 12, "all 13 active states visited");
            check(t.stateAt(t.total) == BattleState.IDLE, "ends idle");
            check(t.releaseTick() < t.clapTick() && t.clapTick() < t.blockedTick(), "clap while attack approaches");

            V3 a = new V3(0, 64, 0), d = new V3(distance, 64, 0), k = new V3(-7, 64, 0);
            check(dist(Choreography.waveFront(t, t.hitTick(), a, d), Choreography.chest(a)) < 1e-6, "wave hits");
            check(dist(Choreography.projectile(t, t.blockedTick(), a, d), Choreography.barrier(a, d)) < 1e-6,
                    "projectile stops at barrier");

            V3 last = a;
            for (int tick = 0; tick < t.total; tick++) {
                V3 feet = Choreography.attackerFeet(t, tick, a, k, 2);
                check(dist(feet, last) < 1.5, "attacker never teleports, tick " + tick);
                last = feet;
            }
            check(dist(last, k.add(0, -2, 0)) < 1e-6, "attacker ends in the crater");

            for (int role = 0; role < 2; role++) {
                Pose before = role == 0 ? Poses.attacker(t, 0) : Poses.defender(t, 0);
                for (int tick = 1; tick <= t.total; tick++) {
                    Pose now = role == 0 ? Poses.attacker(t, tick) : Poses.defender(t, tick);
                    check(maxDelta(before, now) < 0.8f, "pose pops, role " + role + " tick " + tick);
                    before = now;
                }
            }

            int signs = t.start(BattleState.ATTACKER_HAND_SIGNS);
            check(Choreography.orbitAngle(signs + 80, signs, 80) - Choreography.orbitAngle(signs + 79, signs, 80)
                    > 3 * 0.09, "orbit speeds up");
            Pose clasp = Poses.attacker(t, t.start(BattleState.ELEMENTS_MANIFESTING) + 20);
            check(clasp.headPitch() < -0.5f && clasp.rightYaw() < 0 && clasp.leftYaw() > 0, "clasp looking up");
            Pose kneel = Poses.attacker(t, t.start(BattleState.DEFEATED_POSE) + 50);
            check(kneel.drop() > 8 && kneel.headPitch() > 0.5f, "kneeling, head bowed");
        }
        System.out.println("OK: " + checks + " checks passed");
    }
}
