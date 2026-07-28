package me.jadehypixel.annihilation.game.routing;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.LongSupplier;

/** Time-bounded PvP protection with explicit attack/region revocation. */
public final class SpawnProtectionService {
    private final LongSupplier clock;
    private final Map<UUID, Long> protectedUntil = new LinkedHashMap<>();

    public SpawnProtectionService() {
        this(System::currentTimeMillis);
    }

    SpawnProtectionService(LongSupplier clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public synchronized void grant(UUID playerId, Duration duration) {
        Duration checkedDuration = Objects.requireNonNull(duration, "duration");
        if (checkedDuration.isNegative() || checkedDuration.isZero()) {
            throw new IllegalArgumentException("duration must be positive");
        }
        protectedUntil.put(
                Objects.requireNonNull(playerId, "playerId"),
                Math.addExact(clock.getAsLong(), checkedDuration.toMillis()));
    }

    public synchronized boolean protectedNow(UUID playerId) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        Long expiry = protectedUntil.get(checkedPlayer);
        if (expiry == null) {
            return false;
        }
        if (clock.getAsLong() >= expiry) {
            protectedUntil.remove(checkedPlayer);
            return false;
        }
        return true;
    }

    public synchronized boolean revoke(UUID playerId) {
        return protectedUntil.remove(
                Objects.requireNonNull(playerId, "playerId")) != null;
    }

    public synchronized void clear() {
        protectedUntil.clear();
    }
}
