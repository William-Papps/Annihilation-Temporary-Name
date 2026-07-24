package dev.annihilation.anticheat.api;

import java.util.Objects;

public record ForcedRotationRequest(PlayerKey player, ActionSource source, ActionLifetime lifetime,
                                    float yaw, float pitch, float tolerance) implements TrustedServerAction {
    public ForcedRotationRequest {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(lifetime, "lifetime");
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch) || !Float.isFinite(tolerance)
                || tolerance < 0.0F || tolerance > 180.0F) {
            throw new IllegalArgumentException("forced rotation values are invalid");
        }
    }
}
