package dev.annihilation.anticheat.common.uncertainty;

import java.util.Objects;
import java.util.function.LongSupplier;

public final class TickHealthMonitor {
    private static final double NANOS_PER_MILLISECOND = 1_000_000.0D;
    private final LongSupplier nanoClock;
    private long tick;
    private long previousNanos = -1L;
    private double averageMillis = 50.0D;
    private TickHealthSnapshot snapshot = TickHealthSnapshot.healthy(0L);

    public TickHealthMonitor() {
        this(System::nanoTime);
    }

    public TickHealthMonitor(LongSupplier nanoClock) {
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock");
    }

    public synchronized TickHealthSnapshot sample(int packetBacklog) {
        long now = nanoClock.getAsLong();
        double elapsed = previousNanos < 0L ? 50.0D : Math.max(0.0D, (now - previousNanos) / NANOS_PER_MILLISECOND);
        previousNanos = now;
        tick++;
        averageMillis = averageMillis * 0.9D + elapsed * 0.1D;
        boolean degraded = elapsed > 100.0D || averageMillis > 70.0D || packetBacklog > 512;
        snapshot = new TickHealthSnapshot(tick, elapsed, averageMillis, packetBacklog, degraded);
        return snapshot;
    }

    public synchronized TickHealthSnapshot snapshot() {
        return snapshot;
    }
}
