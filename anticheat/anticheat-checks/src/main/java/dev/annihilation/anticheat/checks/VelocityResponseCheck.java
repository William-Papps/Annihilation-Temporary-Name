package dev.annihilation.anticheat.checks;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.EvidenceRecord;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import dev.annihilation.anticheat.common.observation.VelocityObservation;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public final class VelocityResponseCheck {
    public static final String CHECK_ID = "velocity_response_shadow_1_21_11";
    public static final int CHECK_VERSION = 1;
    private static final long MAXIMUM_WINDOW_NANOS = 600_000_000L;
    private final Map<PlayerKey, Probe> probes = new ConcurrentHashMap<>();

    public void observe(VelocityObservation velocity, PlayerStateSnapshot snapshot) {
        Objects.requireNonNull(velocity, "velocity");
        Objects.requireNonNull(snapshot, "snapshot");
        double horizontal = Math.hypot(velocity.velocity().x(), velocity.velocity().z());
        if (horizontal >= 0.25D && snapshot.current().isPresent()) {
            probes.put(snapshot.player(), new Probe(velocity.velocity(), snapshot.current().orElseThrow().position(),
                    velocity.receivedNanos(), 0));
        }
    }

    public CheckEvaluation evaluate(MovementObservation movement, PlayerStateSnapshot snapshot,
                                    Instant timestamp, PlayerContextSnapshot context, boolean clearFullBlockPath) {
        Probe probe = probes.get(snapshot.player());
        if (probe == null) {
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        long age = movement.receivedNanos() - probe.sentNanos();
        if (age < 0L || age > MAXIMUM_WINDOW_NANOS || snapshot.transition()
                || snapshot.uncertainty().score() >= 0.30D || !clearFullBlockPath
                || snapshot.current().isEmpty() || snapshot.current().orElseThrow().horizontalCollision()) {
            probes.remove(snapshot.player());
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        Probe updated = probe.increment();
        probes.put(snapshot.player(), updated);
        if (updated.movementSamples() < 5) {
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        probes.remove(snapshot.player());
        WorldPosition current = snapshot.current().orElseThrow().position();
        MotionVector expected = updated.velocity();
        double expectedHorizontal = Math.hypot(expected.x(), expected.z());
        double dx = current.x() - updated.origin().x();
        double dz = current.z() - updated.origin().z();
        double projected = (dx * expected.x() + dz * expected.z()) / expectedHorizontal;
        double responseRatio = projected / expectedHorizontal;
        if (responseRatio >= 0.08D) {
            return CheckEvaluation.withoutEvidence(CheckResult.VALID);
        }
        EvidenceRecord evidence = CheckEvidenceFactory.create(snapshot, CHECK_ID, CHECK_VERSION,
                CheckResult.SUSPICIOUS, timestamp, Math.max(0.0D, 0.08D - responseRatio),
                Map.of("responseRatio", responseRatio, "projectedDistance", projected),
                Map.of("minimumShadowResponseRatio", 0.08D), context, List.of(),
                "No material response to a strong horizontal server velocity was observed across five movements");
        return new CheckEvaluation(CheckResult.SUSPICIOUS, java.util.Optional.of(evidence));
    }

    public void clear(PlayerKey player) {
        probes.remove(Objects.requireNonNull(player, "player"));
    }

    private record Probe(MotionVector velocity, WorldPosition origin, long sentNanos, int movementSamples) {
        private Probe increment() {
            return new Probe(velocity, origin, sentNanos, movementSamples + 1);
        }
    }
}
