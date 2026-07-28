package dev.annihilation.anticheat.common.observation;

import dev.annihilation.anticheat.api.PlayerKey;
import java.util.Objects;

public record AttackObservation(PlayerKey player, long epoch, long sequence, long receivedNanos,
                                long serverTick, int targetEntityId, boolean sneaking)
        implements PacketObservation {
    public AttackObservation {
        Objects.requireNonNull(player, "player");
        MovementObservation.requireTiming(epoch, sequence, receivedNanos, serverTick);
        if (targetEntityId < 0) throw new IllegalArgumentException("targetEntityId must be non-negative");
    }
}
