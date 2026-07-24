package dev.annihilation.anticheat.simulation;

import java.util.Objects;
import java.util.Optional;

public record MovementPrediction(Optional<LegalMovementEnvelope> envelope, String reason) {
    public MovementPrediction {
        envelope = Objects.requireNonNull(envelope, "envelope");
        Objects.requireNonNull(reason, "reason");
        if (reason.isBlank() || reason.length() > 256) {
            throw new IllegalArgumentException("prediction reason must contain 1-256 characters");
        }
    }

    public static MovementPrediction supported(LegalMovementEnvelope envelope) {
        return new MovementPrediction(Optional.of(envelope), "supported-basic-movement");
    }

    public static MovementPrediction inconclusive(String reason) {
        return new MovementPrediction(Optional.empty(), reason);
    }
}
