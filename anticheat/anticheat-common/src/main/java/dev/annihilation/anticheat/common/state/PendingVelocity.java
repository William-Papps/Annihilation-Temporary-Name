package dev.annihilation.anticheat.common.state;

import dev.annihilation.anticheat.api.MotionVector;
import java.util.Objects;

public record PendingVelocity(MotionVector velocity, long sentSequence, long sentNanos,
                              long expiresAtNanos, boolean consumed) {
    public PendingVelocity {
        Objects.requireNonNull(velocity, "velocity");
        if (sentSequence < 0L || sentNanos < 0L || expiresAtNanos < sentNanos) {
            throw new IllegalArgumentException("invalid pending velocity timing");
        }
    }
}
