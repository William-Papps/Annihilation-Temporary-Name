package dev.annihilation.anticheat.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GrimFlagIngressTest {
    @Test
    void queueIsBoundedAndCountsDroppedAndIgnoredFlags() {
        GrimFlagIngress ingress = new GrimFlagIngress(1);
        ingress.recordFlag(true);
        ingress.recordFlag(false);
        ingress.recordIgnored();
        ingress.offer(observation());
        ingress.offer(observation());

        GrimFlagIngress.Snapshot snapshot = ingress.snapshot();
        assertEquals(2L, snapshot.total());
        assertEquals(1L, snapshot.cancelled());
        assertEquals(1L, snapshot.nativeHandled());
        assertEquals(1L, snapshot.ignored());
        assertEquals(1L, snapshot.dropped());
        assertEquals(1, snapshot.queued());
        assertEquals(1, ingress.drain(10).size());
        assertEquals(0, ingress.snapshot().queued());
    }

    private static GrimFlagObservation observation() {
        return new GrimFlagObservation(
                UUID.fromString("00000000-0000-0000-0000-000000000001"),
                "Player",
                "Simulation",
                DetectionFamily.MOVEMENT,
                "offset=0.25",
                1.0D,
                50,
                false,
                false,
                "2.3.73",
                Instant.EPOCH);
    }
}
