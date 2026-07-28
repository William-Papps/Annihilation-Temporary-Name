package dev.annihilation.anticheat.common.uncertainty;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class TickHealthMonitorTest {
    @Test
    void reportsStallsAsUncertaintyRatherThanCheating() {
        AtomicLong clock = new AtomicLong();
        TickHealthMonitor monitor = new TickHealthMonitor(clock::get);
        assertFalse(monitor.sample(0).degraded());
        clock.addAndGet(150_000_000L);
        assertTrue(monitor.sample(0).degraded());
    }
}
