package dev.annihilation.anticheat.checks;

import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.EvidenceRecord;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import dev.annihilation.anticheat.common.state.KinematicState;
import dev.annihilation.anticheat.common.state.PendingTeleport;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import dev.annihilation.anticheat.simulation.LegalMovementEnvelope;
import dev.annihilation.anticheat.simulation.MovementEnvironment;
import dev.annihilation.anticheat.simulation.MovementPrediction;
import dev.annihilation.anticheat.simulation.Physics_1_21_11;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import dev.annihilation.anticheat.api.PlayerKey;

public final class MovementPredictionCheck {
    public static final String CHECK_ID = "movement_prediction_basic_1_21_11";
    public static final int CHECK_VERSION = 1;
    private static final double VALID_RESIDUAL = 0.03D;
    private static final double SUSPICIOUS_RESIDUAL = 0.10D;
    private final Physics_1_21_11 physics;
    private final java.util.Map<PlayerKey, PositionCadence> cadence = new ConcurrentHashMap<>();

    public MovementPredictionCheck(Physics_1_21_11 physics) {
        this.physics = Objects.requireNonNull(physics, "physics");
    }

    public CheckEvaluation evaluate(PlayerStateSnapshot snapshot, MovementEnvironment environment,
                                    Instant timestamp, List<String> trustedActionDescriptions,
                                    String annihilationClass, String matchPhase) {
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(environment, "environment");
        Objects.requireNonNull(timestamp, "timestamp");
        trustedActionDescriptions = List.copyOf(Objects.requireNonNull(trustedActionDescriptions,
                "trustedActionDescriptions"));

        if (snapshot.transition() || snapshot.uncertainty().score() >= 0.55D
                || snapshot.previous().isEmpty() || snapshot.current().isEmpty()) {
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        KinematicState previous = snapshot.previous().orElseThrow();
        KinematicState current = snapshot.current().orElseThrow();
        if (matchesTeleport(current, snapshot.pendingTeleports())) {
            return CheckEvaluation.withoutEvidence(CheckResult.EXEMPT);
        }

        MovementPrediction prediction = physics.predict(previous, environment);
        if (prediction.envelope().isEmpty()) {
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        LegalMovementEnvelope envelope = prediction.envelope().orElseThrow();
        double residual = envelope.residual(current.position());
        CheckResult result = residual <= VALID_RESIDUAL ? CheckResult.VALID
                : residual <= SUSPICIOUS_RESIDUAL ? CheckResult.SUSPICIOUS : CheckResult.INVALID;
        EvidenceRecord evidence = new EvidenceRecord(snapshot.player(), CHECK_ID, CHECK_VERSION,
                timestamp, snapshot.tickHealth().tick(), snapshot.lastSequence(), result, current.position(),
                Map.of("x", current.position().x(), "y", current.position().y(), "z", current.position().z()),
                Map.of("minX", envelope.minX(), "maxX", envelope.maxX(),
                        "minY", envelope.minY(), "maxY", envelope.maxY(),
                        "minZ", envelope.minZ(), "maxZ", envelope.maxZ()),
                residual, snapshot.uncertainty().score(), snapshot.uncertainty().reasons(),
                trustedActionDescriptions, snapshot.uncertainty().qualitativePingMillis(),
                snapshot.uncertainty().jitterMillis(), snapshot.tickHealth().lastTickMillis(),
                annihilationClass, matchPhase,
                "Received movement was compared with " + envelope.candidates().size()
                        + " deterministic legal candidate(s); residual=" + residual);
        return new CheckEvaluation(result, java.util.Optional.of(evidence));
    }

    public CheckEvaluation evaluateLive(MovementObservation observation, PlayerStateSnapshot snapshot,
                                        MovementEnvironment environment, Instant timestamp,
                                        List<String> trustedActionDescriptions,
                                        String annihilationClass, String matchPhase) {
        Objects.requireNonNull(observation, "observation");
        if (!observation.positionChanged()) {
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        PositionCadence previousCadence = cadence.put(snapshot.player(),
                new PositionCadence(observation.serverTick(), observation.receivedNanos()));
        if (previousCadence == null) {
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        long tickDelta = observation.serverTick() - previousCadence.serverTick();
        long intervalNanos = observation.receivedNanos() - previousCadence.receivedNanos();
        if (tickDelta != 1L || intervalNanos < 25_000_000L || intervalNanos > 80_000_000L) {
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        return evaluate(snapshot, environment, timestamp, trustedActionDescriptions,
                annihilationClass, matchPhase);
    }

    public void clear(PlayerKey player) {
        cadence.remove(Objects.requireNonNull(player, "player"));
    }

    private static boolean matchesTeleport(KinematicState current, List<PendingTeleport> teleports) {
        return teleports.stream().anyMatch(teleport ->
                teleport.destination().distanceSquared(current.position()) <= 0.25D);
    }

    private record PositionCadence(long serverTick, long receivedNanos) {
    }
}
