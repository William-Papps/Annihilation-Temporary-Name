package me.jadehypixel.annihilation.scoreboard;

import java.util.Objects;

/** Public-safe projection of an authoritative boss encounter. */
public record BossScoreboardView(
        State state,
        String displayName,
        long nextSpawnAtEpochMillis
) {
    public BossScoreboardView {
        state = Objects.requireNonNull(state, "state");
        displayName = displayName == null ? "" : displayName.trim();
        if (state == State.ACTIVE && displayName.isEmpty()) {
            throw new IllegalArgumentException("An active boss needs a display name");
        }
        if (nextSpawnAtEpochMillis < 0L) {
            throw new IllegalArgumentException("nextSpawnAtEpochMillis cannot be negative");
        }
    }

    public static BossScoreboardView hidden() {
        return new BossScoreboardView(State.HIDDEN, "", 0L);
    }

    public static BossScoreboardView preparing() {
        return new BossScoreboardView(State.PREPARING, "", 0L);
    }

    public static BossScoreboardView spawning() {
        return new BossScoreboardView(State.SPAWNING, "", 0L);
    }

    public static BossScoreboardView active(String displayName) {
        return new BossScoreboardView(State.ACTIVE, displayName, 0L);
    }

    public static BossScoreboardView cooldown(long nextSpawnAtEpochMillis) {
        return new BossScoreboardView(
                State.COOLDOWN, "", Math.max(0L, nextSpawnAtEpochMillis));
    }

    public static BossScoreboardView unavailable(boolean administrator) {
        return new BossScoreboardView(
                administrator ? State.NOT_CONFIGURED : State.UNAVAILABLE,
                "",
                0L);
    }

    public boolean countdownVisible() {
        return state == State.COOLDOWN;
    }

    public enum State {
        HIDDEN,
        PREPARING,
        SPAWNING,
        ACTIVE,
        COOLDOWN,
        NOT_CONFIGURED,
        UNAVAILABLE
    }
}
