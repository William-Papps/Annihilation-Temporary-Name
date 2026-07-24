package dev.annihilation.anticheat.api;

import java.util.Objects;

public record CollisionModifierRequest(PlayerKey player, ActionSource source, ActionLifetime lifetime,
                                       CollisionModifierType type, WorldKey world, int x, int y, int z,
                                       String priorState, String resultingState, String visibility)
        implements TrustedServerAction {
    public CollisionModifierRequest {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(lifetime, "lifetime");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(world, "world");
        priorState = state(priorState, "priorState");
        resultingState = state(resultingState, "resultingState");
        visibility = state(visibility, "visibility");
    }

    private static String state(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank() || value.length() > 128) {
            throw new IllegalArgumentException(name + " must contain 1-128 characters");
        }
        return value;
    }
}
