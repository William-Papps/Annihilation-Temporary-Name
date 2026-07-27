package me.jadehypixel.annihilation.boss;

public enum BossLifecycleState {
    DISABLED,
    WAITING_FOR_PHASE_4,
    CONFIGURATION_BLOCKED,
    SPAWNING,
    ACTIVE,
    DEATH_RESOLUTION,
    COOLDOWN,
    MATCH_ENDED
}
