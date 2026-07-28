package dev.annihilation.anticheat.bridge;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;

final class GrimFlagIngress {
    private final ArrayBlockingQueue<GrimFlagObservation> queue;
    private final AtomicLong totalFlags = new AtomicLong();
    private final AtomicLong cancelledFlags = new AtomicLong();
    private final AtomicLong nativeHandledFlags = new AtomicLong();
    private final AtomicLong ignoredFlags = new AtomicLong();
    private final AtomicLong droppedFlags = new AtomicLong();

    GrimFlagIngress(int capacity) {
        if (capacity < 1 || capacity > 65_536) {
            throw new IllegalArgumentException("capacity must be in [1, 65536]");
        }
        queue = new ArrayBlockingQueue<>(capacity);
    }

    void recordFlag(boolean cancelled) {
        totalFlags.incrementAndGet();
        if (cancelled) {
            cancelledFlags.incrementAndGet();
        } else {
            nativeHandledFlags.incrementAndGet();
        }
    }

    void recordIgnored() {
        ignoredFlags.incrementAndGet();
    }

    void offer(GrimFlagObservation observation) {
        if (!queue.offer(observation)) {
            droppedFlags.incrementAndGet();
        }
    }

    List<GrimFlagObservation> drain(int maximum) {
        if (maximum < 1) {
            throw new IllegalArgumentException("maximum must be positive");
        }
        List<GrimFlagObservation> drained = new ArrayList<>(Math.min(maximum, queue.size()));
        queue.drainTo(drained, maximum);
        return List.copyOf(drained);
    }

    Snapshot snapshot() {
        return new Snapshot(totalFlags.get(), cancelledFlags.get(), nativeHandledFlags.get(),
                ignoredFlags.get(), droppedFlags.get(), queue.size());
    }

    record Snapshot(long total, long cancelled, long nativeHandled, long ignored,
                    long dropped, int queued) {
    }
}
