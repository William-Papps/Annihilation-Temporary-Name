package dev.annihilation.anticheat.common.state;

import dev.annihilation.anticheat.common.observation.PacketObservation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

public final class BoundedObservationMailbox {
    private final int capacity;
    private final PriorityQueue<PacketObservation> queue;
    private long rejected;

    public BoundedObservationMailbox(int capacity) {
        if (capacity < 8 || capacity > 65_536) {
            throw new IllegalArgumentException("capacity must be in [8, 65536]");
        }
        this.capacity = capacity;
        this.queue = new PriorityQueue<>(capacity, Comparator.comparingLong(PacketObservation::sequence));
    }

    public synchronized boolean offer(PacketObservation observation) {
        if (queue.size() >= capacity) {
            rejected++;
            return false;
        }
        queue.add(observation);
        return true;
    }

    public synchronized List<PacketObservation> drain(int maximum) {
        if (maximum <= 0) {
            throw new IllegalArgumentException("maximum must be positive");
        }
        List<PacketObservation> drained = new ArrayList<>(Math.min(maximum, queue.size()));
        while (drained.size() < maximum && !queue.isEmpty()) {
            drained.add(queue.remove());
        }
        return List.copyOf(drained);
    }

    public synchronized int size() {
        return queue.size();
    }

    public synchronized long rejected() {
        return rejected;
    }
}
