package dev.annihilation.anticheat.common.observation;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldPosition;
import java.util.Objects;

public record MovementObservation(PlayerKey player, long epoch, long sequence, long receivedNanos,
                                  long serverTick, WorldPosition position, boolean positionChanged,
                                  boolean rotationChanged, boolean onGround, boolean horizontalCollision,
                                  String packetType)
        implements PacketObservation {
    public MovementObservation {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(position, "position");
        packetType = Objects.requireNonNull(packetType, "packetType").trim();
        if (packetType.isEmpty() || packetType.length() > 96) {
            throw new IllegalArgumentException("packetType must contain 1-96 characters");
        }
        requireTiming(epoch, sequence, receivedNanos, serverTick);
    }

    public MovementObservation(PlayerKey player, long epoch, long sequence, long receivedNanos,
                               long serverTick, WorldPosition position, boolean positionChanged,
                               boolean rotationChanged, boolean onGround, boolean horizontalCollision) {
        this(player, epoch, sequence, receivedNanos, serverTick, position, positionChanged,
                rotationChanged, onGround, horizontalCollision, "synthetic_movement");
    }

    static void requireTiming(long epoch, long sequence, long nanos, long tick) {
        if (epoch < 0L || sequence < 0L || nanos < 0L || tick < 0L) {
            throw new IllegalArgumentException("observation timing must be non-negative");
        }
    }
}
