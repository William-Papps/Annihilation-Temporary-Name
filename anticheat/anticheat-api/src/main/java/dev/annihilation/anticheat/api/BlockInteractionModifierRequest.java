package dev.annihilation.anticheat.api;

import java.util.Objects;

public record BlockInteractionModifierRequest(PlayerKey player, ActionSource source, ActionLifetime lifetime,
                                              InteractionModifierType type, WorldKey world,
                                              int x, int y, int z, long interactionSequence)
        implements TrustedServerAction {
    public BlockInteractionModifierRequest {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(lifetime, "lifetime");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(world, "world");
        if (interactionSequence < 0L) {
            throw new IllegalArgumentException("interactionSequence must be non-negative");
        }
    }
}
