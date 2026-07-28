package dev.annihilation.anticheat.common.state;

import dev.annihilation.anticheat.common.observation.PacketObservation;
import java.util.Objects;

public record StateTransition(PacketObservation observation, PlayerStateSnapshot before,
                              PlayerStateSnapshot after) {
    public StateTransition {
        Objects.requireNonNull(observation, "observation");
        Objects.requireNonNull(before, "before");
        Objects.requireNonNull(after, "after");
        if (!observation.player().equals(before.player()) || !observation.player().equals(after.player())) {
            throw new IllegalArgumentException("transition player mismatch");
        }
    }
}
