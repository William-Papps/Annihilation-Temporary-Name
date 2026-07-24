package dev.annihilation.anticheat.common.state;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.WorldPosition;
import java.util.Objects;

public record KinematicState(WorldPosition position, MotionVector velocity, boolean onGround,
                             boolean horizontalCollision, PlayerInput input) {
    public KinematicState {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(velocity, "velocity");
        Objects.requireNonNull(input, "input");
    }
}
