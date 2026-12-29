package com.fourelements.core;

/**
 * Model rotations in radians. Negative arm pitch raises the arm forwards, negative right-arm yaw and
 * positive left-arm yaw move the hands inwards, negative head pitch looks up, negative lean falls back.
 * drop lowers the whole model, in model pixels (16 per block).
 */
public record Pose(float headPitch,
                   float rightPitch, float rightYaw, float rightRoll,
                   float leftPitch, float leftYaw, float leftRoll,
                   float rightLeg, float leftLeg,
                   float lean, float drop) {

    public static final Pose REST = new Pose(0, 0, 0, 0.08f, 0, 0, -0.08f, 0, 0, 0, 0);

    public Pose lerp(Pose o, float t) {
        return new Pose(mix(headPitch, o.headPitch, t),
                mix(rightPitch, o.rightPitch, t), mix(rightYaw, o.rightYaw, t), mix(rightRoll, o.rightRoll, t),
                mix(leftPitch, o.leftPitch, t), mix(leftYaw, o.leftYaw, t), mix(leftRoll, o.leftRoll, t),
                mix(rightLeg, o.rightLeg, t), mix(leftLeg, o.leftLeg, t),
                mix(lean, o.lean, t), mix(drop, o.drop, t));
    }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
}
