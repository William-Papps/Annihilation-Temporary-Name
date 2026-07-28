package dev.annihilation.anticheat.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.state.KinematicState;
import dev.annihilation.anticheat.common.state.PlayerInput;
import dev.annihilation.anticheat.simulation.collision.CollisionAvailability;
import dev.annihilation.anticheat.simulation.collision.CollisionSnapshot;
import org.junit.jupiter.api.Test;

class Physics_1_21_11Test {
    private static final WorldKey WORLD = new WorldKey("minecraft:overworld");

    @Test
    void simulationIsDeterministicForGroundSprint() {
        Physics_1_21_11 physics = new Physics_1_21_11();
        PlayerInput input = new PlayerInput(true, false, false, false, false, false, true);
        KinematicState prior = new KinematicState(new WorldPosition(WORLD, 0.5D, 1.0D, 0.5D, 0.0F, 0.0F),
                MotionVector.ZERO, true, false, input);
        CollisionSnapshot collision = collision(CollisionAvailability.AVAILABLE);
        MovementEnvironment environment = MovementEnvironment.ordinary(collision, input);
        SimulatedMovement first = physics.simulate(prior, input, environment, collision);
        SimulatedMovement second = physics.simulate(prior, input, environment, collision);
        assertEquals(first, second);
        assertEquals(0.63D, first.state().position().z(), 1.0E-12D);
    }

    @Test
    void unavailableCollisionMakesPredictionInconclusive() {
        PlayerInput input = PlayerInput.NONE;
        KinematicState prior = new KinematicState(new WorldPosition(WORLD, 0.5D, 1.0D, 0.5D, 0.0F, 0.0F),
                MotionVector.ZERO, true, false, input);
        MovementPrediction prediction = new Physics_1_21_11().predict(prior,
                MovementEnvironment.ordinary(collision(CollisionAvailability.UNAVAILABLE), input));
        assertTrue(prediction.envelope().isEmpty());
    }

    @Test
    void observedGroundDisplacementIsConvertedToPostTravelVelocityBeforeNextTick() {
        KinematicState observed = new KinematicState(new WorldPosition(WORLD, 0.5D, 1.0D, 0.63D, 0.0F, 0.0F),
                new MotionVector(0.0D, 0.0D, 0.13D), true, false, PlayerInput.NONE);
        KinematicState reconstructed = new Physics_1_21_11().reconstructPostTravelVelocity(observed);
        assertEquals(0.13D * Physics_1_21_11.AIR_HORIZONTAL_DRAG
                * Physics_1_21_11.DEFAULT_GROUND_SLIPPERINESS,
                reconstructed.velocity().z(), 1.0E-12D);
        assertEquals(0.0D, reconstructed.velocity().y(), 1.0E-12D);
    }

    @Test
    void observedAirDisplacementUsesAirAndVerticalDragOrdering() {
        KinematicState observed = new KinematicState(new WorldPosition(WORLD, 0.5D, 2.0D, 0.5D, 0.0F, 0.0F),
                new MotionVector(0.1D, 0.42D, 0.2D), false, false, PlayerInput.NONE);
        KinematicState reconstructed = new Physics_1_21_11().reconstructPostTravelVelocity(observed);
        assertEquals(0.091D, reconstructed.velocity().x(), 1.0E-12D);
        assertEquals((0.42D - Physics_1_21_11.GRAVITY) * Physics_1_21_11.VERTICAL_DRAG,
                reconstructed.velocity().y(), 1.0E-12D);
    }

    private static CollisionSnapshot collision(CollisionAvailability availability) {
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
                return availability;
            }

            @Override
            public boolean isFullBlock(int x, int y, int z) {
                return y <= 0;
            }
        };
    }
}
