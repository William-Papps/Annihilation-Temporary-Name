package me.jadehypixel.annihilation.combat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Absolute-expiry combat tags shared by match leave and death handling.
 *
 * <p>Tags are deliberately not represented by one scheduled task per player.
 * Reading a tag also prunes expired state.</p>
 */
public final class CombatTagTracker {
    private final Clock clock;
    private final Map<UUID, Instant> expiresAt = new HashMap<>();

    public CombatTagTracker() {
        this(Clock.systemUTC());
    }

    CombatTagTracker(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public synchronized void tag(UUID playerId, Duration duration) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        Duration checkedDuration = Objects.requireNonNull(duration, "duration");
        if (checkedDuration.isNegative()) {
            throw new IllegalArgumentException("duration cannot be negative");
        }
        Instant candidate = clock.instant().plus(checkedDuration);
        expiresAt.merge(checkedPlayer, candidate,
                (current, replacement) -> current.isAfter(replacement)
                        ? current : replacement);
    }

    public synchronized boolean isTagged(UUID playerId) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        Instant expiry = expiresAt.get(checkedPlayer);
        if (expiry == null) {
            return false;
        }
        if (!expiry.isAfter(clock.instant())) {
            expiresAt.remove(checkedPlayer);
            return false;
        }
        return true;
    }

    public synchronized void clear(UUID playerId) {
        expiresAt.remove(Objects.requireNonNull(playerId, "playerId"));
    }

    public synchronized void clearAll() {
        expiresAt.clear();
    }
}
