package dev.annihilation.anticheat.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.annihilation.anticheat.checks.MovementPredictionCheck;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.replay.ReplayCodec;
import dev.annihilation.anticheat.replay.ReplayFrame;
import dev.annihilation.anticheat.replay.ReplayRunner;
import dev.annihilation.anticheat.replay.ReplayTrace;
import dev.annihilation.anticheat.simulation.Physics_1_21_11;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReplayFrameworkTest {
    private final ReplayRunner runner = new ReplayRunner(new MovementPredictionCheck(new Physics_1_21_11()));

    @Test
    void codecRoundTripAndReplayAreDeterministic() {
        ReplayTrace original = ReplayFixtures.legalGroundSprint();
        ReplayCodec codec = new ReplayCodec();
        ReplayTrace decoded = codec.decode(codec.encode(original));
        assertEquals(original, decoded);
        assertEquals(runner.run(original), runner.run(decoded));
        assertEquals(CheckResult.VALID, runner.run(decoded).getFirst().result());
    }

    @Test
    void impossibleMovementIsInvalidWhileUncertaintyIsInconclusive() {
        assertEquals(CheckResult.INVALID, runner.run(ReplayFixtures.impossibleGroundSprint()).getFirst().result());
        ReplayTrace base = ReplayFixtures.impossibleGroundSprint();
        ReplayFrame frame = base.frames().getFirst();
        ReplayTrace uncertain = new ReplayTrace(base.player(), base.world(), List.of(new ReplayFrame(
                frame.sequence(), frame.serverTick(), frame.priorPosition(), frame.priorVelocity(),
                frame.priorOnGround(), frame.input(), frame.receivedPosition(), 0.8D, false, frame.flatGroundY())));
        assertEquals(CheckResult.INCONCLUSIVE, runner.run(uncertain).getFirst().result());
    }
}
