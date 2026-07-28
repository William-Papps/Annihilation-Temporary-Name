package dev.annihilation.anticheat.common.alert;

import dev.annihilation.anticheat.common.evidence.ShadowEvidence;
import java.time.Instant;
import java.util.Objects;

public record AlertEvent(ShadowEvidence evidence, long additionalTriggers, Instant emittedAt) {
    public AlertEvent {
        Objects.requireNonNull(evidence, "evidence");
        Objects.requireNonNull(emittedAt, "emittedAt");
        if (additionalTriggers < 0L) {
            throw new IllegalArgumentException("additionalTriggers must be non-negative");
        }
    }
}
