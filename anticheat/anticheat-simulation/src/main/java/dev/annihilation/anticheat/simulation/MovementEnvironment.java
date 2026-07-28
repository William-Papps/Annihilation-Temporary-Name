package dev.annihilation.anticheat.simulation;

import dev.annihilation.anticheat.common.state.PlayerInput;
import dev.annihilation.anticheat.simulation.collision.CollisionSnapshot;
import java.util.Objects;
import java.util.Optional;

public record MovementEnvironment(CollisionSnapshot collision, Optional<PlayerInput> knownInput,
                                  int speedAmplifier, int jumpBoostAmplifier,
                                  boolean slowFalling, boolean levitation,
                                  boolean ordinaryWalkingMode) {
    public MovementEnvironment {
        Objects.requireNonNull(collision, "collision");
        knownInput = Objects.requireNonNull(knownInput, "knownInput");
        if (speedAmplifier < -1 || speedAmplifier > 255 || jumpBoostAmplifier < -1 || jumpBoostAmplifier > 255) {
            throw new IllegalArgumentException("effect amplifiers are outside the supported range");
        }
    }

    public static MovementEnvironment ordinary(CollisionSnapshot collision, PlayerInput input) {
        return new MovementEnvironment(collision, Optional.of(input), -1, -1, false, false, true);
    }
}
