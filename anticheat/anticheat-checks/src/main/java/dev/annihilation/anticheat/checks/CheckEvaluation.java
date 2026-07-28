package dev.annihilation.anticheat.checks;

import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.EvidenceRecord;
import java.util.Objects;
import java.util.Optional;

public record CheckEvaluation(CheckResult result, Optional<EvidenceRecord> evidence) {
    public CheckEvaluation {
        Objects.requireNonNull(result, "result");
        evidence = Objects.requireNonNull(evidence, "evidence");
    }

    public static CheckEvaluation withoutEvidence(CheckResult result) {
        return new CheckEvaluation(result, Optional.empty());
    }
}
