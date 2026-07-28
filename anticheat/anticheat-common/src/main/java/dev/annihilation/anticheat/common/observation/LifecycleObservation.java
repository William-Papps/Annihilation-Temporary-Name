package dev.annihilation.anticheat.common.observation;

import dev.annihilation.anticheat.api.PlayerKey;
import java.util.Objects;

public record LifecycleObservation(PlayerKey player, long epoch, long sequence, long receivedNanos,
                                   long serverTick, Kind kind) implements PacketObservation {
    public LifecycleObservation {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(kind, "kind");
        MovementObservation.requireTiming(epoch, sequence, receivedNanos, serverTick);
    }

    public enum Kind {
        JOIN,
        RESPAWN,
        WORLD_CHANGE,
        DEATH,
        DISCONNECT,
        STABLE
    }
}
