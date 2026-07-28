package dev.annihilation.anticheat.common.observation;

import dev.annihilation.anticheat.api.PlayerKey;
import java.util.Objects;

public record PacketAnomalyObservation(PlayerKey player, long epoch, long sequence, long receivedNanos,
                                       long serverTick, Kind kind, String packetType) implements PacketObservation {
    public PacketAnomalyObservation {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(kind, "kind");
        packetType = Objects.requireNonNull(packetType, "packetType").trim();
        if (packetType.isEmpty() || packetType.length() > 96) {
            throw new IllegalArgumentException("packetType must contain 1-96 characters");
        }
        MovementObservation.requireTiming(epoch, sequence, receivedNanos, serverTick);
    }

    public enum Kind {
        NON_FINITE_OR_OUT_OF_RANGE,
        MALFORMED_ORDERING,
        EXCESSIVE_RATE
    }
}
