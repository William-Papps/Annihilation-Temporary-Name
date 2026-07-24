package dev.annihilation.anticheat.common.alert;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Objects;

public final class BoundedAlertOutbox {
    private final int capacity;
    private final ArrayDeque<PublishedAlertEvent> events = new ArrayDeque<>();
    private long nextSequence = 1L;
    private long dropped;

    public BoundedAlertOutbox(int capacity) {
        if (capacity < 1 || capacity > 100_000) {
            throw new IllegalArgumentException("capacity must be in [1, 100000]");
        }
        this.capacity = capacity;
    }

    public synchronized PublishedAlertEvent publish(AlertEvent event) {
        PublishedAlertEvent published = new PublishedAlertEvent(nextSequence++, Objects.requireNonNull(event, "event"));
        if (events.size() == capacity) {
            events.removeFirst();
            dropped++;
        }
        events.addLast(published);
        return published;
    }

    public synchronized List<PublishedAlertEvent> after(long sequence, int maximum) {
        if (sequence < 0L || maximum < 1 || maximum > 1_000) {
            throw new IllegalArgumentException("invalid outbox query");
        }
        return events.stream().filter(event -> event.sequence() > sequence).limit(maximum).toList();
    }

    public synchronized int size() {
        return events.size();
    }

    public synchronized long dropped() {
        return dropped;
    }
}
