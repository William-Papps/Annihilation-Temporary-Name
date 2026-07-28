package dev.annihilation.anticheat.checks;

import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.EvidenceRecord;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import dev.annihilation.anticheat.common.state.KinematicState;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import dev.annihilation.anticheat.simulation.collision.CollisionAvailability;
import dev.annihilation.anticheat.simulation.collision.CollisionSnapshot;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class InvalidGroundCheck {
    public static final String CHECK_ID = "invalid_ground_full_block_1_21_11";
    public static final int CHECK_VERSION = 1;

    public CheckEvaluation evaluate(MovementObservation observation, PlayerStateSnapshot snapshot,
                                    CollisionSnapshot collision, Instant timestamp,
                                    PlayerContextSnapshot context) {
        Objects.requireNonNull(observation, "observation");
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(collision, "collision");
        if (!observation.positionChanged() || !observation.onGround() || snapshot.transition()
                || snapshot.current().isEmpty() || snapshot.previous().isEmpty()
                || snapshot.uncertainty().score() >= 0.35D
                || !snapshot.pendingTeleports().isEmpty() || !snapshot.pendingVelocities().isEmpty()
                || collision.availability() != CollisionAvailability.AVAILABLE) {
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        KinematicState current = snapshot.current().orElseThrow();
        int supportY = floor(current.position().y() - 0.01D);
        double x = current.position().x();
        double z = current.position().z();
        if (collision.isFullBlock(floor(x - 0.299D), supportY, floor(z - 0.299D))
                || collision.isFullBlock(floor(x - 0.299D), supportY, floor(z + 0.299D))
                || collision.isFullBlock(floor(x + 0.299D), supportY, floor(z - 0.299D))
                || collision.isFullBlock(floor(x + 0.299D), supportY, floor(z + 0.299D))) {
            return CheckEvaluation.withoutEvidence(CheckResult.VALID);
        }
        double deltaY = current.position().y() - snapshot.previous().orElseThrow().position().y();
        EvidenceRecord evidence = CheckEvidenceFactory.create(snapshot, CHECK_ID, CHECK_VERSION,
                CheckResult.SUSPICIOUS, timestamp, Math.abs(deltaY),
                Map.of("deltaY", deltaY, "claimedGround", 1.0D), Map.of("fullBlockSupport", 1.0D),
                context, List.of(), "Client claimed ground without full-block support in an otherwise full-block snapshot");
        return new CheckEvaluation(CheckResult.SUSPICIOUS, java.util.Optional.of(evidence));
    }

    private static int floor(double value) {
        int integer = (int) value;
        return value < integer ? integer - 1 : integer;
    }
}
