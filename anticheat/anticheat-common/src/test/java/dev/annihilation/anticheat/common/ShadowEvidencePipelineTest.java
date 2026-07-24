package dev.annihilation.anticheat.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.alert.AlertAggregator;
import dev.annihilation.anticheat.common.alert.AlertPolicy;
import dev.annihilation.anticheat.common.alert.BoundedAlertOutbox;
import dev.annihilation.anticheat.common.alert.StaffAlertAccess;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.config.ReloadableSnapshot;
import dev.annihilation.anticheat.common.evidence.EvidenceAccumulator;
import dev.annihilation.anticheat.common.evidence.CheckMaturity;
import dev.annihilation.anticheat.common.evidence.EvidenceFamily;
import dev.annihilation.anticheat.common.evidence.EvidencePolicy;
import dev.annihilation.anticheat.common.evidence.EvidenceRecord;
import dev.annihilation.anticheat.common.evidence.EvidenceSeverity;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.evidence.ReplayId;
import dev.annihilation.anticheat.common.evidence.ShadowEvidence;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ShadowEvidencePipelineTest {
    private static final PlayerKey PLAYER = new PlayerKey(UUID.fromString("00000000-0000-0000-0000-000000000042"));
    private static final WorldKey WORLD = new WorldKey("minecraft:overworld");
    private static final PlayerContextSnapshot CONTEXT = new PlayerContextSnapshot(
            "TestPlayer", "scout", "RED", "PHASE_3", "match-1", 1L);

    @Test
    void accumulationCreatesStructuredEvidenceAndReplayReferences() {
        EvidenceAccumulator accumulator = accumulator();
        ShadowEvidence first = accumulator.accumulate(finding(Instant.EPOCH), CONTEXT,
                new ReplayId("R-12345678"), CheckMaturity.EXPERIMENTAL, EvidenceFamily.MOVEMENT, "none", "none");
        ShadowEvidence second = accumulator.accumulate(finding(Instant.EPOCH.plusSeconds(1)), CONTEXT,
                new ReplayId("R-ABCDEFGH"), CheckMaturity.EXPERIMENTAL, EvidenceFamily.MOVEMENT, "none", "none");

        assertTrue(first.id().value().startsWith("E-"));
        assertEquals("R-12345678", first.replayId().value());
        assertEquals(2L, second.evidenceCount());
        assertTrue(second.violationLevel() > first.violationLevel());
        assertNotEquals(first.id(), second.id());
    }

    @Test
    void duplicateSuppressionAggregatesInsteadOfSpamming() {
        AlertAggregator aggregator = new AlertAggregator(new AlertPolicy(EvidenceSeverity.LOW,
                Duration.ofSeconds(1), Duration.ZERO, Duration.ofSeconds(1)));
        ShadowEvidence first = accumulator().accumulate(finding(Instant.EPOCH), CONTEXT,
                new ReplayId("R-12345678"), CheckMaturity.EXPERIMENTAL, EvidenceFamily.MOVEMENT, "none", "none");
        ShadowEvidence second = accumulator().accumulate(finding(Instant.EPOCH.plusMillis(100)), CONTEXT,
                new ReplayId("R-ABCDEFGH"), CheckMaturity.EXPERIMENTAL, EvidenceFamily.MOVEMENT, "none", "none");

        assertTrue(aggregator.accept(first, Instant.EPOCH).isPresent());
        assertTrue(aggregator.accept(second, Instant.EPOCH.plusMillis(100)).isEmpty());
        var flushed = aggregator.flushDue(Instant.EPOCH.plusSeconds(2));
        assertEquals(1, flushed.size());
        assertEquals(1L, flushed.getFirst().additionalTriggers());
    }

    @Test
    void severityFilterAndBoundedNotificationQueueAreSafe() {
        ShadowEvidence low = accumulator().accumulate(finding(Instant.EPOCH), CONTEXT,
                new ReplayId("R-12345678"), CheckMaturity.EXPERIMENTAL, EvidenceFamily.MOVEMENT, "none", "none");
        AlertAggregator highOnly = new AlertAggregator(new AlertPolicy(EvidenceSeverity.HIGH,
                Duration.ZERO, Duration.ZERO, Duration.ZERO));
        assertTrue(highOnly.accept(low, Instant.EPOCH).isEmpty());

        AlertAggregator all = new AlertAggregator(new AlertPolicy(EvidenceSeverity.LOW,
                Duration.ZERO, Duration.ZERO, Duration.ZERO));
        BoundedAlertOutbox outbox = new BoundedAlertOutbox(2);
        outbox.publish(all.accept(low, Instant.EPOCH).orElseThrow());
        outbox.publish(all.accept(low, Instant.EPOCH.plusSeconds(1)).orElseThrow());
        outbox.publish(all.accept(low, Instant.EPOCH.plusSeconds(2)).orElseThrow());
        assertEquals(2, outbox.size());
        assertEquals(1L, outbox.dropped());
        assertEquals(2, outbox.after(0L, 10).size());
    }

    @Test
    void permissionGateRequiresPermissionAndHonoursLocalToggle() {
        assertTrue(StaffAlertAccess.shouldReceive(true, false));
        assertFalse(StaffAlertAccess.shouldReceive(false, false));
        assertFalse(StaffAlertAccess.shouldReceive(true, true));
    }

    @Test
    void invalidReloadRetainsLastValidSnapshot() {
        ReloadableSnapshot<String> snapshot = new ReloadableSnapshot<>();
        snapshot.initialize(() -> "valid-one");
        assertFalse(snapshot.reload(() -> { throw new IllegalArgumentException("invalid"); }));
        assertEquals("valid-one", snapshot.current());
        assertTrue(snapshot.reload(() -> "valid-two"));
        assertEquals("valid-two", snapshot.current());
    }

    private static EvidenceAccumulator accumulator() {
        return new EvidenceAccumulator(new EvidencePolicy(Duration.ofMinutes(10), 2.0D, 5.0D, 10.0D));
    }

    private static EvidenceRecord finding(Instant timestamp) {
        return new EvidenceRecord(PLAYER, "movement_prediction_basic_1_21_11", 1, timestamp, 1L, 1L,
                CheckResult.SUSPICIOUS, new WorldPosition(WORLD, 1.0D, 64.0D, 1.0D, 0.0F, 0.0F),
                Map.of("x", 1.0D), Map.of("maxX", 0.8D), 0.2D, 0.0D, List.of(), List.of(),
                45, 2.0D, 50.0D, "scout", "PHASE_3", "Synthetic deterministic test evidence");
    }
}
