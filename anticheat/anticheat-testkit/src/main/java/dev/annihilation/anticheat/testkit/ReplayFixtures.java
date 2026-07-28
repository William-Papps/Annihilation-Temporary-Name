package dev.annihilation.anticheat.testkit;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.state.KinematicState;
import dev.annihilation.anticheat.common.state.PlayerInput;
import dev.annihilation.anticheat.replay.ReplayFrame;
import dev.annihilation.anticheat.replay.ReplayTrace;
import dev.annihilation.anticheat.simulation.MovementEnvironment;
import dev.annihilation.anticheat.simulation.Physics_1_21_11;
import dev.annihilation.anticheat.simulation.SimulatedMovement;
import dev.annihilation.anticheat.simulation.collision.CollisionAvailability;
import dev.annihilation.anticheat.simulation.collision.CollisionSnapshot;
import java.util.List;
import java.util.UUID;

public final class ReplayFixtures {
    public static final PlayerKey PLAYER = new PlayerKey(UUID.fromString("00000000-0000-0000-0000-000000000001"));
    public static final WorldKey WORLD = new WorldKey("minecraft:overworld");

    private ReplayFixtures() {
    }

    public static ReplayTrace legalGroundSprint() {
        PlayerInput input = new PlayerInput(true, false, false, false, false, false, true);
        WorldPosition position = new WorldPosition(WORLD, 0.5D, 1.0D, 0.5D, 0.0F, 0.0F);
        KinematicState prior = new KinematicState(position, MotionVector.ZERO, true, false, input);
        CollisionSnapshot collision = flatGround(0);
        SimulatedMovement movement = new Physics_1_21_11().simulate(prior, input,
                MovementEnvironment.ordinary(collision, input), collision);
        ReplayFrame frame = new ReplayFrame(1L, 1L, position, MotionVector.ZERO, true, input,
                movement.state().position(), 0.0D, false, 0);
        return new ReplayTrace(PLAYER, WORLD, List.of(frame));
    }

    public static ReplayTrace impossibleGroundSprint() {
        ReplayTrace legal = legalGroundSprint();
        ReplayFrame base = legal.frames().getFirst();
        WorldPosition impossible = new WorldPosition(WORLD, base.receivedPosition().x() + 1.0D,
                base.receivedPosition().y(), base.receivedPosition().z(), 0.0F, 0.0F);
        return new ReplayTrace(PLAYER, WORLD, List.of(new ReplayFrame(base.sequence(), base.serverTick(),
                base.priorPosition(), base.priorVelocity(), base.priorOnGround(), base.input(), impossible,
                0.0D, false, base.flatGroundY())));
    }

    public static CollisionSnapshot flatGround(int groundY) {
        return new CollisionSnapshot() {
            @Override
            public WorldKey world() {
                return WORLD;
            }

            @Override
            public long version() {
                return 1L;
            }

            @Override
            public CollisionAvailability availability() {
                return CollisionAvailability.AVAILABLE;
            }

            @Override
            public boolean isFullBlock(int x, int y, int z) {
                return y <= groundY;
            }
        };
    }
}
