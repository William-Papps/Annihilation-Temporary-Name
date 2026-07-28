package dev.annihilation.anticheat.common.observation;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.state.PlayerInput;
import java.util.Objects;

public record InputObservation(PlayerKey player, long epoch, long sequence, long receivedNanos,
                               long serverTick, PlayerInput input) implements PacketObservation {
    public InputObservation {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(input, "input");
        MovementObservation.requireTiming(epoch, sequence, receivedNanos, serverTick);
    }
}
