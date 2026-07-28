package dev.annihilation.anticheat.common.observation;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import java.util.Objects;

public record VelocityObservation(PlayerKey player, long epoch, long sequence, long receivedNanos,
                                  long serverTick, MotionVector velocity) implements PacketObservation {
    public VelocityObservation {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(velocity, "velocity");
        MovementObservation.requireTiming(epoch, sequence, receivedNanos, serverTick);
    }
}
