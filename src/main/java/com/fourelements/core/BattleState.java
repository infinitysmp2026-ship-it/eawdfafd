package com.fourelements.core;

public enum BattleState {
    IDLE, INITIALIZING, STORM_STARTING, ATTACKER_SUMMONING, ELEMENTS_MANIFESTING,
    ATTACKER_HAND_SIGNS, ATTACK_LAUNCH, DEFENDER_CLAP, DEFENDER_SUMMONING,
    DEFENDER_HAND_MOVEMENT, SONIC_WAVE_RELEASE, ATTACKER_IMPACT, DEFEATED_POSE, FINISHING;

    /** The only legal forward transition. Cancelling to IDLE is always allowed. */
    public BattleState next() {
        return this == FINISHING ? IDLE : values()[ordinal() + 1];
    }

    public boolean canMoveTo(BattleState target) {
        return target == IDLE || target == next();
    }
}
