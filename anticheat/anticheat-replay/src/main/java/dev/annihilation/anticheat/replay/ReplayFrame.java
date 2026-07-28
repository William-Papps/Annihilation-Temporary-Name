package dev.annihilation.anticheat.replay;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.state.PlayerInput;
import java.util.Objects;

public record ReplayFrame(long sequence, long serverTick, WorldPosition priorPosition,
                          MotionVector priorVelocity, boolean priorOnGround, PlayerInput input,
                          WorldPosition receivedPosition, double uncertainty, boolean transition,
                          int flatGroundY) {
    public ReplayFrame {
        if (sequence < 0L || serverTick < 0L || !Double.isFinite(uncertainty)
                || uncertainty < 0.0D || uncertainty > 1.0D) {
            throw new IllegalArgumentException("invalid replay frame metadata");
        }
        Objects.requireNonNull(priorPosition, "priorPosition");
        Objects.requireNonNull(priorVelocity, "priorVelocity");
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(receivedPosition, "receivedPosition");
        if (!priorPosition.world().equals(receivedPosition.world())) {
            throw new IllegalArgumentException("replay frame positions must share a world");
        }
    }
}
