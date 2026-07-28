package dev.annihilation.anticheat.common.observation;

import dev.annihilation.anticheat.api.PlayerKey;
import java.util.Objects;

public record TeleportConfirmObservation(PlayerKey player, long epoch, long sequence, long receivedNanos,
                                         long serverTick, int teleportId) implements PacketObservation {
    public TeleportConfirmObservation {
        Objects.requireNonNull(player, "player");
        MovementObservation.requireTiming(epoch, sequence, receivedNanos, serverTick);
    }
}
