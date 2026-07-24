package dev.annihilation.anticheat.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import dev.annihilation.anticheat.common.observation.LifecycleObservation;
import dev.annihilation.anticheat.common.observation.PacketAnomalyObservation;
import dev.annihilation.anticheat.common.observation.VelocityObservation;
import dev.annihilation.anticheat.common.state.KinematicState;
import dev.annihilation.anticheat.common.state.PlayerInput;
import dev.annihilation.anticheat.common.state.PlayerStateEngine;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import dev.annihilation.anticheat.common.uncertainty.ConnectionUncertainty;
import dev.annihilation.anticheat.common.uncertainty.TickHealthSnapshot;
import dev.annihilation.anticheat.simulation.collision.CollisionAvailability;
import dev.annihilation.anticheat.simulation.collision.CollisionSnapshot;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DeterministicChecksTest {
    private static final PlayerKey PLAYER = new PlayerKey(UUID.fromString("00000000-0000-0000-0000-000000000043"));
    private static final WorldKey WORLD = new WorldKey("minecraft:overworld");
    private static final WorldPosition POSITION = new WorldPosition(WORLD, 0.5D, 64.0D, 0.5D, 0.0F, 0.0F);
    private static final PlayerContextSnapshot CONTEXT = new PlayerContextSnapshot("TestPlayer", "civilian", "RED", "PHASE_1", "match", 1L);

    @Test
    void orderedLivePacketFlowReachesTimerCheckAndCreatesEvidence() {
        PlayerStateEngine engine = new PlayerStateEngine(256);
        TimerCheck timer = new TimerCheck();
        engine.open(PLAYER);
        long stableSequence = engine.nextSequence(PLAYER);
        engine.ingest(new LifecycleObservation(PLAYER, 0L, stableSequence, 0L, 0L,
                LifecycleObservation.Kind.STABLE));
        engine.drain(PLAYER, 1, TickHealthSnapshot.healthy(0L), ignored -> { });
        List<CheckEvaluation> findings = new ArrayList<>();
        for (int index = 0; index < 126; index++) {
            int sample = index;
            long sequence = engine.nextSequence(PLAYER);
            MovementObservation packet = movement(sequence, index * 40_000_000L);
            assertTrue(engine.ingest(packet));
            engine.drain(PLAYER, 1, TickHealthSnapshot.healthy(index + 1L), transition ->
                    findings.add(timer.evaluate(packet, transition.after(), Instant.EPOCH.plusMillis(sample * 40L), CONTEXT)));
        }
        assertTrue(findings.stream().anyMatch(result -> result.evidence().isPresent()));
    }

    @Test
    void impossiblePacketProducesSanitizedInvalidEvidence() {
        PacketAnomalyObservation anomaly = new PacketAnomalyObservation(PLAYER, 0L, 10L, 1L, 1L,
                PacketAnomalyObservation.Kind.NON_FINITE_OR_OUT_OF_RANGE, "PLAYER_POSITION");
        CheckEvaluation result = new ImpossiblePacketCheck().evaluate(anomaly, snapshot(10L), Instant.EPOCH, CONTEXT);
        assertEquals(CheckResult.INVALID, result.result());
        assertTrue(result.evidence().isPresent());
    }

    @Test
    void invalidGroundRequiresAnAvailableFullBlockSnapshot() {
        CheckEvaluation result = new InvalidGroundCheck().evaluate(movement(2L, 2L), snapshot(2L),
                collision(false), Instant.EPOCH, CONTEXT);
        assertEquals(CheckResult.SUSPICIOUS, result.result());
        assertTrue(result.evidence().isPresent());
    }

    @Test
    void missingVelocityResponseCreatesShadowEvidenceAfterFiveMovements() {
        VelocityResponseCheck check = new VelocityResponseCheck();
        check.observe(new VelocityObservation(PLAYER, 0L, 1L, 1L, 1L,
                new MotionVector(0.8D, 0.0D, 0.0D)), snapshot(1L));
        CheckEvaluation result = null;
        for (int index = 0; index < 5; index++) {
            result = check.evaluate(movement(index + 2L, 50_000_000L * (index + 1L)), snapshot(index + 2L),
                    Instant.EPOCH.plusMillis(index * 50L), CONTEXT, true);
        }
        assertEquals(CheckResult.SUSPICIOUS, result.result());
        assertTrue(result.evidence().isPresent());
    }

    private static MovementObservation movement(long sequence, long nanos) {
        return new MovementObservation(PLAYER, 0L, sequence, nanos, sequence, POSITION,
                true, false, true, false);
    }

    private static PlayerStateSnapshot snapshot(long sequence) {
        KinematicState state = new KinematicState(POSITION, MotionVector.ZERO, true, false, PlayerInput.NONE);
        return new PlayerStateSnapshot(PLAYER, 0L, sequence, Optional.of(state), Optional.of(state), List.of(),
                List.of(), ConnectionUncertainty.certain(), TickHealthSnapshot.healthy(sequence), false);
    }

    private static CollisionSnapshot collision(boolean support) {
        return new CollisionSnapshot() {
            public WorldKey world() { return WORLD; }
            public long version() { return 1L; }
            public CollisionAvailability availability() { return CollisionAvailability.AVAILABLE; }
            public boolean isFullBlock(int x, int y, int z) { return support; }
        };
    }
}
