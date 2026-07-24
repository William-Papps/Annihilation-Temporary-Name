package dev.annihilation.anticheat.common.observation;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import java.util.Objects;

public record DigObservation(PlayerKey player, long epoch, long sequence, long receivedNanos,
                             long serverTick, WorldKey world, int x, int y, int z,
                             Action action, int protocolSequence) implements PacketObservation {
    public DigObservation {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(action, "action");
        MovementObservation.requireTiming(epoch, sequence, receivedNanos, serverTick);
        if (protocolSequence < 0) throw new IllegalArgumentException("protocolSequence must be non-negative");
    }

    public enum Action { START, ABORT, FINISH }
}
