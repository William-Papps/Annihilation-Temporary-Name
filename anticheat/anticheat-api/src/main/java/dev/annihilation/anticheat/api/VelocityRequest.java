package dev.annihilation.anticheat.api;

import java.util.Objects;

public record VelocityRequest(PlayerKey player, ActionSource source, ActionLifetime lifetime,
                              MotionVector velocity, boolean additive) implements TrustedServerAction {
    private static final double MAXIMUM_SQUARED_MAGNITUDE = 100.0D;

    public VelocityRequest {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(lifetime, "lifetime");
        Objects.requireNonNull(velocity, "velocity");
        if (velocity.lengthSquared() > MAXIMUM_SQUARED_MAGNITUDE) {
            throw new IllegalArgumentException("velocity exceeds the integration safety bound");
        }
    }
}
