package dev.annihilation.anticheat.common.state;

import dev.annihilation.anticheat.api.WorldPosition;
import java.util.Objects;

public record PendingTeleport(int teleportId, WorldPosition destination, long sentSequence,
                              long sentNanos, long expiresAtNanos, boolean confirmed) {
    public PendingTeleport {
        Objects.requireNonNull(destination, "destination");
        if (sentSequence < 0L || sentNanos < 0L || expiresAtNanos < sentNanos) {
            throw new IllegalArgumentException("invalid pending teleport timing");
        }
    }

    public PendingTeleport confirm() {
        return new PendingTeleport(teleportId, destination, sentSequence, sentNanos, expiresAtNanos, true);
    }
}
