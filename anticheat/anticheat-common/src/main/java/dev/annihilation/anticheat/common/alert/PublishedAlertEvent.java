package dev.annihilation.anticheat.common.alert;

import java.util.Objects;

public record PublishedAlertEvent(long sequence, AlertEvent event) {
    public PublishedAlertEvent {
        if (sequence <= 0L) {
            throw new IllegalArgumentException("sequence must be positive");
        }
        Objects.requireNonNull(event, "event");
    }
}
