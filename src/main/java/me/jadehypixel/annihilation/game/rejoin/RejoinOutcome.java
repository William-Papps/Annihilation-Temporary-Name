package me.jadehypixel.annihilation.game.rejoin;

/** Explicit, mutually-exclusive result applied when a player rejoins. */
public enum RejoinOutcome {
    RESTORE_SNAPSHOT,
    LOGGER_ACTIVE,
    RESPAWN_WITH_KIT,
    MATCH_ENDED
}
