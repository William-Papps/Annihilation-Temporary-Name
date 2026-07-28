package dev.annihilation.anticheat.common.alert;

import dev.annihilation.anticheat.common.evidence.EvidenceSeverity;
import java.time.Duration;
import java.util.Objects;

public record AlertPolicy(EvidenceSeverity minimumSeverity, Duration duplicateWindow,
                          Duration playerCooldown, Duration checkCooldown) {
    public AlertPolicy {
        Objects.requireNonNull(minimumSeverity, "minimumSeverity");
        validate(duplicateWindow, "duplicateWindow");
        validate(playerCooldown, "playerCooldown");
        validate(checkCooldown, "checkCooldown");
    }

    private static void validate(Duration duration, String name) {
        Objects.requireNonNull(duration, name);
        if (duration.isNegative() || duration.compareTo(Duration.ofHours(1)) > 0) {
            throw new IllegalArgumentException(name + " must be in [0, 1 hour]");
        }
    }
}
