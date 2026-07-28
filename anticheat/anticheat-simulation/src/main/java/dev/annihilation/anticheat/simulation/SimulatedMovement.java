package dev.annihilation.anticheat.simulation;

import dev.annihilation.anticheat.common.state.KinematicState;
import dev.annihilation.anticheat.common.state.PlayerInput;
import java.util.Objects;

public record SimulatedMovement(PlayerInput input, KinematicState state, boolean collided) {
    public SimulatedMovement {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(state, "state");
    }
}
