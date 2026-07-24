package dev.annihilation.anticheat.common.observation;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldPosition;
import java.util.Objects;

public record ServerTeleportObservation(PlayerKey player, long epoch, long sequence, long receivedNanos,
                                        long serverTick, int teleportId, WorldPosition destination)
        implements PacketObservation {
    public ServerTeleportObservation {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(destination, "destination");
        MovementObservation.requireTiming(epoch, sequence, receivedNanos, serverTick);
    }
}
