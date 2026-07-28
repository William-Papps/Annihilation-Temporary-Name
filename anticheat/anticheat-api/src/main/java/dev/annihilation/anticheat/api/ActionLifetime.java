package dev.annihilation.anticheat.api;

import java.time.Duration;
import java.util.Objects;

public record ActionLifetime(Duration duration) {
    private static final Duration MAXIMUM = Duration.ofMinutes(30);

    public ActionLifetime {
        Objects.requireNonNull(duration, "duration");
        if (duration.isNegative() || duration.isZero() || duration.compareTo(MAXIMUM) > 0) {
            throw new IllegalArgumentException("duration must be greater than zero and at most 30 minutes");
        }
    }

    public long expiresAt(long nowNanos) {
        try {
            return Math.addExact(nowNanos, duration.toNanos());
        } catch (ArithmeticException ignored) {
            return Long.MAX_VALUE;
        }
    }
}
