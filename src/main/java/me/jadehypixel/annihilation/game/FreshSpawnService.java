package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.classes.cooldown.MonotonicClock;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Records game spawns so progression systems can exclude protected fresh-spawn kills.
 */
public final class FreshSpawnService {
    private final MonotonicClock clock;
    private final Map<UUID, Long> spawnedAtNanos = new HashMap<>();

    public FreshSpawnService() {
        this(MonotonicClock.system());
    }

    public FreshSpawnService(MonotonicClock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void recordSpawn(UUID playerId) {
        spawnedAtNanos.put(Objects.requireNonNull(playerId, "playerId"), clock.nanoTime());
    }

    public boolean isFresh(UUID playerId, Duration protectionDuration) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        Duration checkedDuration = Objects.requireNonNull(protectionDuration, "protectionDuration");
        if (checkedDuration.isNegative()) {
            throw new IllegalArgumentException("protectionDuration cannot be negative");
        }
        Long spawnedAt = spawnedAtNanos.get(checkedPlayer);
        if (spawnedAt == null || checkedDuration.isZero()) {
            return false;
        }
        long age = Math.max(0L, clock.nanoTime() - spawnedAt);
        if (age >= checkedDuration.toNanos()) {
            spawnedAtNanos.remove(checkedPlayer, spawnedAt);
            return false;
        }
        return true;
    }

    /** Ends fresh-spawn protection after an action such as travelling through a team portal. */
    public boolean clear(UUID playerId) {
        return spawnedAtNanos.remove(Objects.requireNonNull(playerId, "playerId")) != null;
    }

    public void clear() {
        spawnedAtNanos.clear();
    }
}
