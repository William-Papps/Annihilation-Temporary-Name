package dev.annihilation.anticheat.api;

import java.util.Objects;

/** A bounded combat exception; client attack validation only consumes applicable client actions. */
public record CombatModifierRequest(PlayerKey player, ActionSource source, ActionLifetime lifetime,
                                    CombatModifierType type, double maximumRange,
                                    String expectedEffect) implements TrustedServerAction {
    public CombatModifierRequest {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(lifetime, "lifetime");
        Objects.requireNonNull(type, "type");
        expectedEffect = Objects.requireNonNull(expectedEffect, "expectedEffect").trim();
        if (!Double.isFinite(maximumRange) || maximumRange < 0.0D || maximumRange > 32.0D
                || expectedEffect.isEmpty() || expectedEffect.length() > 256) {
            throw new IllegalArgumentException("invalid combat modifier bounds");
        }
    }
}
