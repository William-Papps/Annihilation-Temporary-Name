package dev.annihilation.anticheat.common.observation;

import dev.annihilation.anticheat.api.PlayerKey;
import java.util.Objects;

/** Ordered hotbar-selection packet used to invalidate ambiguous mining reconstructions. */
public record HeldItemObservation(PlayerKey player, long epoch, long sequence, long receivedNanos,
                                  long serverTick, int slot) implements PacketObservation {
    public HeldItemObservation {
        Objects.requireNonNull(player, "player");
        MovementObservation.requireTiming(epoch, sequence, receivedNanos, serverTick);
        if (slot < 0 || slot > 8) throw new IllegalArgumentException("hotbar slot must be in [0, 8]");
    }
}
