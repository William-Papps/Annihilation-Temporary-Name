package dev.annihilation.anticheat.api;

import java.util.Objects;
import java.util.UUID;

/** Immutable diagnostic view of one registered, bounded action. */
public record ActiveTrustedAction(UUID id, long startTick, long expiryTick,
                                  long registeredAtNanos, long expiresAtNanos,
                                  TrustedServerAction action) {
    public ActiveTrustedAction {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(action, "action");
        if (startTick < 0L || expiryTick <= startTick || expiresAtNanos <= registeredAtNanos) {
            throw new IllegalArgumentException("invalid trusted action timing");
        }
    }
}
