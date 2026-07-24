package dev.annihilation.anticheat.common.evidence;

import java.time.Duration;
import java.util.Objects;

public record EvidencePolicy(Duration halfLife, double mediumScore, double highScore,
                             double criticalScore) {
    public EvidencePolicy {
        Objects.requireNonNull(halfLife, "halfLife");
        if (halfLife.isZero() || halfLife.isNegative() || halfLife.compareTo(Duration.ofDays(7)) > 0
                || !Double.isFinite(mediumScore) || !Double.isFinite(highScore)
                || !Double.isFinite(criticalScore) || mediumScore <= 0.0D
                || highScore <= mediumScore || criticalScore <= highScore) {
            throw new IllegalArgumentException("invalid evidence policy");
        }
    }

    public static EvidencePolicy conservative() {
        return new EvidencePolicy(Duration.ofMinutes(10), 8.0D, 18.0D, 35.0D);
    }
}
