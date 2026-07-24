package dev.annihilation.anticheat.api;

import java.util.Objects;

public record TeleportRequest(PlayerKey player, ActionSource source, ActionLifetime lifetime,
                              WorldPosition destination, double tolerance) implements TrustedServerAction {
    public TeleportRequest {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(lifetime, "lifetime");
        Objects.requireNonNull(destination, "destination");
        if (!Double.isFinite(tolerance) || tolerance < 0.0D || tolerance > 2.0D) {
            throw new IllegalArgumentException("teleport tolerance must be in [0, 2]");
        }
    }
}
