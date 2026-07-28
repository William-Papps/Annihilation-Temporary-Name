package dev.annihilation.anticheat.api;

import java.util.Map;
import java.util.Objects;

public record MovementModifierRequest(PlayerKey player, ActionSource source, ActionLifetime lifetime,
                                      MovementModifierType type, Map<String, Double> parameters)
        implements TrustedServerAction {
    public MovementModifierRequest {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(lifetime, "lifetime");
        Objects.requireNonNull(type, "type");
        parameters = Map.copyOf(Objects.requireNonNull(parameters, "parameters"));
        if (parameters.size() > 16 || parameters.entrySet().stream().anyMatch(entry ->
                entry.getKey().isBlank() || entry.getKey().length() > 48
                        || !Double.isFinite(entry.getValue()))) {
            throw new IllegalArgumentException("movement parameters are invalid");
        }
    }
}
