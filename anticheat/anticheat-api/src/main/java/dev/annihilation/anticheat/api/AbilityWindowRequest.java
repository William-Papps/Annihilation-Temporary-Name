package dev.annihilation.anticheat.api;

import java.util.Objects;
import java.util.Set;

public record AbilityWindowRequest(PlayerKey player, ActionSource source, ActionLifetime lifetime,
                                   Set<AbilityDomain> domains, String explanation)
        implements TrustedServerAction {
    public AbilityWindowRequest {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(lifetime, "lifetime");
        domains = Set.copyOf(Objects.requireNonNull(domains, "domains"));
        if (domains.isEmpty()) {
            throw new IllegalArgumentException("at least one ability domain is required");
        }
        Objects.requireNonNull(explanation, "explanation");
        if (explanation.isBlank() || explanation.length() > 256) {
            throw new IllegalArgumentException("explanation must contain 1-256 characters");
        }
    }
}
