package me.jadehypixel.annihilation.combat.logout;

/** One-way state machine for a spawned logout body. */
public enum CombatLogoutState {
    ACTIVE,
    RECLAIMING,
    KILLED,
    EXPIRED_SAFE,
    RESOLVED;

    public boolean terminal() {
        return this == KILLED
                || this == EXPIRED_SAFE
                || this == RESOLVED;
    }
}
