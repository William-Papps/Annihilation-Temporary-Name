package dev.annihilation.anticheat.api;

import java.util.Objects;

/**
 * A bounded mining rule for one player and one block. A wildcard coordinate is intentionally not
 * supported: game integrations must register the exact interaction they are changing.
 */
public record MiningModifierRequest(PlayerKey player, ActionSource source, ActionLifetime lifetime,
                                    MiningModifierType type, WorldKey world, int x, int y, int z,
                                    double maximumSpeedMultiplier, String expectedEffect)
        implements TrustedServerAction {
    public MiningModifierRequest {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(lifetime, "lifetime");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(world, "world");
        expectedEffect = Objects.requireNonNull(expectedEffect, "expectedEffect").trim();
        if (!Double.isFinite(maximumSpeedMultiplier) || maximumSpeedMultiplier <= 0.0D
                || maximumSpeedMultiplier > 100.0D || expectedEffect.isEmpty()
                || expectedEffect.length() > 256) {
            throw new IllegalArgumentException("invalid mining modifier bounds");
        }
    }
}
