package dev.annihilation.anticheat.checks;

import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.EvidenceRecord;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.observation.PacketAnomalyObservation;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ImpossiblePacketCheck {
    public static final String CHECK_ID = "impossible_packet_values_1_21_11";
    public static final int CHECK_VERSION = 1;

    public CheckEvaluation evaluate(PacketAnomalyObservation anomaly, PlayerStateSnapshot snapshot,
                                    Instant timestamp, PlayerContextSnapshot context) {
        Objects.requireNonNull(anomaly, "anomaly");
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(timestamp, "timestamp");
        Objects.requireNonNull(context, "context");
        if (snapshot.current().isEmpty()) {
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        CheckResult result = anomaly.kind() == PacketAnomalyObservation.Kind.EXCESSIVE_RATE
                ? CheckResult.SUSPICIOUS : CheckResult.INVALID;
        EvidenceRecord evidence = CheckEvidenceFactory.create(snapshot, CHECK_ID, CHECK_VERSION, result,
                timestamp, 1.0D, Map.of("anomalyKind", (double) anomaly.kind().ordinal()),
                Map.of("allowed", 0.0D), context, List.of(),
                "Rejected sanitized " + anomaly.packetType() + " packet invariant: " + anomaly.kind());
        return new CheckEvaluation(result, java.util.Optional.of(evidence));
    }
}
