package dev.annihilation.anticheat.common.metrics;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

public final class ProcessingMetrics {
    private final LongAdder observations = new LongAdder();
    private final LongAdder processingNanos = new LongAdder();
    private final AtomicLong maximumNanos = new AtomicLong();

    public void record(long elapsedNanos) {
        if (elapsedNanos < 0L) {
            throw new IllegalArgumentException("elapsedNanos must be non-negative");
        }
        observations.increment();
        processingNanos.add(elapsedNanos);
        maximumNanos.accumulateAndGet(elapsedNanos, Math::max);
    }

    public Snapshot snapshot() {
        long count = observations.sum();
        long total = processingNanos.sum();
        return new Snapshot(count, count == 0L ? 0.0D : (double) total / count, maximumNanos.get());
    }

    public record Snapshot(long observations, double averageNanos, long maximumNanos) {
    }
}
