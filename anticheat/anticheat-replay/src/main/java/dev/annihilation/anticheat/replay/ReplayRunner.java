package dev.annihilation.anticheat.replay;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.checks.CheckEvaluation;
import dev.annihilation.anticheat.checks.MovementPredictionCheck;
import dev.annihilation.anticheat.common.state.KinematicState;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import dev.annihilation.anticheat.common.uncertainty.ConnectionUncertainty;
import dev.annihilation.anticheat.common.uncertainty.TickHealthSnapshot;
import dev.annihilation.anticheat.simulation.MovementEnvironment;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ReplayRunner {
    private final MovementPredictionCheck movementCheck;

    public ReplayRunner(MovementPredictionCheck movementCheck) {
        this.movementCheck = Objects.requireNonNull(movementCheck, "movementCheck");
    }

    public List<CheckEvaluation> run(ReplayTrace trace) {
        Objects.requireNonNull(trace, "trace");
        List<CheckEvaluation> evaluations = new ArrayList<>(trace.frames().size());
        for (ReplayFrame frame : trace.frames()) {
            KinematicState prior = new KinematicState(frame.priorPosition(), frame.priorVelocity(),
                    frame.priorOnGround(), false, frame.input());
            MotionVector measured = new MotionVector(
                    frame.receivedPosition().x() - frame.priorPosition().x(),
                    frame.receivedPosition().y() - frame.priorPosition().y(),
                    frame.receivedPosition().z() - frame.priorPosition().z());
            KinematicState received = new KinematicState(frame.receivedPosition(), measured, false, false, frame.input());
            ConnectionUncertainty uncertainty = new ConnectionUncertainty(frame.uncertainty(), 0.0D, 0.0D,
                    -1, frame.uncertainty() == 0.0D ? List.of() : List.of("replay-injected-uncertainty"));
            PlayerStateSnapshot snapshot = new PlayerStateSnapshot(trace.player(), 0L, frame.sequence(),
                    Optional.of(prior), Optional.of(received), List.of(), List.of(), uncertainty,
                    TickHealthSnapshot.healthy(frame.serverTick()), frame.transition());
            MovementEnvironment environment = MovementEnvironment.ordinary(
                    new FlatGroundCollisionSnapshot(trace.world(), frame.flatGroundY()), frame.input());
            evaluations.add(movementCheck.evaluate(snapshot, environment, Instant.EPOCH.plusMillis(frame.serverTick()),
                    List.of(), "synthetic", "replay"));
        }
        return List.copyOf(evaluations);
    }
}
