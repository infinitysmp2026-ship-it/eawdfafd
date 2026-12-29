package com.fourelements.core;

/** World positions of everything that moves, as pure functions of the battle tick. */
public final class Choreography {
    private Choreography() {}

    public static double clamp01(double v) { return Math.max(0, Math.min(1, v)); }

    public static double smooth(double v) {
        double t = clamp01(v);
        return t * t * (3 - 2 * t);
    }

    public static float yawTowards(V3 from, V3 to) {
        return (float) Math.toDegrees(Math.atan2(-(to.x() - from.x()), to.z() - from.z()));
    }

    /** Attacker feet position: still, then thrown back in an arc, then sinking into the crater. */
    public static V3 attackerFeet(Timeline t, int tick, V3 start, V3 landing, double sink) {
        if (tick < t.hitTick()) return start;
        double fly = clamp01((tick - t.hitTick()) / (double) Timeline.LAND_DELAY);
        V3 pos = start.lerp(landing, 1 - (1 - fly) * (1 - fly));
        pos = pos.add(0, Math.sin(Math.PI * fly) * 1.6, 0);
        if (tick > t.landTick()) pos = pos.add(0, -sink * clamp01((tick - t.landTick()) / 4.0), 0);
        return pos;
    }

    /** Orbit angle in radians; spins up smoothly from accelStart without ever jumping. */
    public static double orbitAngle(int tick, int accelStart, int accelTicks) {
        double base = 0.09;
        double extra = 0.26;
        double angle = base * tick;
        double s = tick - accelStart;
        if (s > 0) {
            angle += s < accelTicks ? extra * s * s / (2.0 * accelTicks) : extra * (s - accelTicks / 2.0);
        }
        return angle;
    }

    /** A point on a vertical ring standing behind someone. */
    public static V3 backRing(V3 feet, V3 forward, double angle, double radius) {
        V3 center = feet.add(forward.mul(-1.8)).add(0, 1.9, 0);
        return center.add(forward.right().mul(Math.cos(angle) * radius)).add(0, Math.sin(angle) * radius, 0);
    }

    /** A point on a horizontal ring around someone's whole body. */
    public static V3 bodyRing(V3 feet, double angle, double radius) {
        return feet.add(Math.cos(angle) * radius, 1.1 + Math.sin(angle * 2) * 0.35, Math.sin(angle) * radius);
    }

    /** Where element 0..3 descends from the sky. progress 0 = sky, 1 = in formation. */
    public static V3 descend(V3 feet, V3 forward, int element, double progress, V3 target) {
        double a = element * Math.PI / 2 + Math.PI / 4;
        V3 sky = feet.add(Math.cos(a) * 9, 16, Math.sin(a) * 9);
        double p = smooth(progress);
        double swirl = (1 - p) * 2.5;
        return sky.lerp(target, p).add(Math.cos(p * 9 + a) * swirl, 0, Math.sin(p * 9 + a) * swirl);
    }

    public static V3 chest(V3 feet) { return feet.add(0, 1.3, 0); }

    public static V3 attackerHands(V3 feet, V3 forward) { return chest(feet).add(forward.mul(0.7)); }

    /** The defender's right hand, including the circle it draws. */
    public static V3 defenderHand(Timeline t, int tick, V3 feet, V3 forward) {
        V3 rest = feet.add(forward.mul(0.75)).add(forward.right().mul(0.3)).add(0, 1.35, 0);
        int start = t.start(BattleState.DEFENDER_HAND_MOVEMENT);
        int length = t.duration(BattleState.DEFENDER_HAND_MOVEMENT);
        if (tick < start || tick > start + length) return rest;
        double p = (tick - start) / (double) length;
        double phase = p * Math.PI * 4;
        double size = Math.sin(Math.PI * p) * 0.55;
        return rest.add(forward.right().mul(Math.cos(phase) * size)).add(0, Math.sin(phase) * size, 0);
    }

    /** The point where the attacker's projectile is stopped. */
    public static V3 barrier(V3 attackerFeet, V3 defenderFeet) {
        V3 back = attackerFeet.sub(defenderFeet).flatDirection();
        return chest(defenderFeet).add(back.mul(2.8));
    }

    public static V3 projectile(Timeline t, int tick, V3 attackerFeet, V3 defenderFeet) {
        V3 forward = defenderFeet.sub(attackerFeet).flatDirection();
        double p = clamp01((tick - t.releaseTick()) / (double) (t.blockedTick() - t.releaseTick()));
        return attackerHands(attackerFeet, forward).lerp(barrier(attackerFeet, defenderFeet), p * (0.55 + 0.45 * p));
    }

    /** Centre of the Sonic Wave front. It reaches the attacker's chest exactly at hitTick. */
    public static V3 waveFront(Timeline t, int tick, V3 attackerFeet, V3 defenderFeet) {
        V3 forward = attackerFeet.sub(defenderFeet).flatDirection();
        V3 hand = defenderHand(t, t.waveTick(), defenderFeet, forward);
        double p = clamp01((tick - t.waveTick()) / (double) t.waveTicks);
        return hand.lerp(chest(attackerFeet), p);
    }
}
