package dev.annihilation.anticheat.simulation;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.state.KinematicState;
import dev.annihilation.anticheat.common.state.PlayerInput;
import dev.annihilation.anticheat.simulation.collision.CollisionAvailability;
import dev.annihilation.anticheat.simulation.collision.CollisionSnapshot;
import java.util.ArrayList;
import java.util.List;

/**
 * Narrow, version-labelled milestone simulator. Constants require live/capture confirmation before enforcement.
 */
public final class Physics_1_21_11 {
    public static final double GRAVITY = 0.08D;
    public static final double VERTICAL_DRAG = 0.98D;
    public static final double AIR_HORIZONTAL_DRAG = 0.91D;
    public static final double DEFAULT_GROUND_SLIPPERINESS = 0.6D;
    public static final double GROUND_ACCELERATION = 0.1D;
    public static final double AIR_ACCELERATION = 0.02D;
    public static final double SPRINT_MULTIPLIER = 1.3D;
    public static final double JUMP_IMPULSE = 0.42D;
    private static final double PLAYER_HALF_WIDTH = 0.3D;
    private static final double PLAYER_HEIGHT = 1.8D;

    public MovementPrediction predict(KinematicState prior, MovementEnvironment environment) {
        if (!environment.ordinaryWalkingMode()) {
            return MovementPrediction.inconclusive("unsupported-player-movement-mode");
        }
        CollisionSnapshot collision = environment.collision();
        if (collision.availability() != CollisionAvailability.AVAILABLE
                || !collision.world().equals(prior.position().world())) {
            return MovementPrediction.inconclusive("collision-snapshot-unavailable-or-wrong-world");
        }
        if (environment.slowFalling() || environment.levitation()) {
            return MovementPrediction.inconclusive("unsupported-vertical-effect");
        }

        // OrderedPlayerState can observe displacement but not the client's post-travel delta movement.
        // Reconstruct the latter using the same end-of-tick drag ordering before applying next input.
        KinematicState reconstructedPrior = reconstructPostTravelVelocity(prior);
        List<PlayerInput> inputs = environment.knownInput().map(List::of).orElseGet(this::plausibleInputs);
        List<SimulatedMovement> candidates = inputs.stream()
                .map(input -> simulate(reconstructedPrior, input, environment, collision))
                .toList();
        return MovementPrediction.supported(LegalMovementEnvelope.from(candidates));
    }

    public SimulatedMovement simulate(KinematicState prior, PlayerInput input,
                                      MovementEnvironment environment, CollisionSnapshot collision) {
        MotionVector velocity = prior.velocity();
        double vx = velocity.x();
        double vy = velocity.y();
        double vz = velocity.z();

        if (prior.onGround() && input.jump()) {
            vy = JUMP_IMPULSE + Math.max(0, environment.jumpBoostAmplifier() + 1) * 0.1D;
        }

        double forward = input.forwardAxis();
        double strafe = input.strafeAxis();
        double inputLength = Math.sqrt(forward * forward + strafe * strafe);
        if (inputLength > 1.0D) {
            forward /= inputLength;
            strafe /= inputLength;
        }
        double acceleration = prior.onGround() ? GROUND_ACCELERATION : AIR_ACCELERATION;
        if (input.sprint()) {
            acceleration *= SPRINT_MULTIPLIER;
        }
        if (environment.speedAmplifier() >= 0) {
            acceleration *= 1.0D + 0.2D * (environment.speedAmplifier() + 1);
        }
        double radians = Math.toRadians(prior.position().yaw());
        double sin = Math.sin(radians);
        double cos = Math.cos(radians);
        vx += (strafe * cos - forward * sin) * acceleration;
        vz += (forward * cos + strafe * sin) * acceleration;

        WorldPosition proposed = new WorldPosition(prior.position().world(),
                prior.position().x() + vx, prior.position().y() + vy, prior.position().z() + vz,
                prior.position().yaw(), prior.position().pitch());
        boolean collided = intersectsFullBlock(proposed, collision);
        WorldPosition resultingPosition = collided ? prior.position() : proposed;
        if (collided) {
            vx = 0.0D;
            vy = Math.min(0.0D, vy);
            vz = 0.0D;
        }

        vy = (vy - GRAVITY) * VERTICAL_DRAG;
        double horizontalDrag = prior.onGround()
                ? AIR_HORIZONTAL_DRAG * DEFAULT_GROUND_SLIPPERINESS : AIR_HORIZONTAL_DRAG;
        vx *= horizontalDrag;
        vz *= horizontalDrag;
        boolean onGround = hasSupportingBlock(resultingPosition, collision) && vy <= 0.0D;
        return new SimulatedMovement(input, new KinematicState(resultingPosition,
                new MotionVector(vx, vy, vz), onGround, collided, input), collided);
    }

    KinematicState reconstructPostTravelVelocity(KinematicState observed) {
        MotionVector displacement = observed.velocity();
        double horizontalDrag = observed.onGround()
                ? AIR_HORIZONTAL_DRAG * DEFAULT_GROUND_SLIPPERINESS : AIR_HORIZONTAL_DRAG;
        double vertical = observed.onGround() && Math.abs(displacement.y()) < 1.0E-7D
                ? 0.0D : (displacement.y() - GRAVITY) * VERTICAL_DRAG;
        return new KinematicState(observed.position(), new MotionVector(displacement.x() * horizontalDrag,
                vertical, displacement.z() * horizontalDrag), observed.onGround(),
                observed.horizontalCollision(), observed.input());
    }

    private List<PlayerInput> plausibleInputs() {
        List<PlayerInput> inputs = new ArrayList<>(72);
        boolean[] values = {false, true};
        for (int forward = -1; forward <= 1; forward++) {
            for (int strafe = -1; strafe <= 1; strafe++) {
                for (boolean jump : values) {
                    for (boolean sprint : values) {
                        inputs.add(new PlayerInput(forward > 0, forward < 0, strafe > 0, strafe < 0,
                                jump, false, sprint));
                    }
                }
            }
        }
        return List.copyOf(inputs);
    }

    private static boolean intersectsFullBlock(WorldPosition position, CollisionSnapshot collision) {
        int minX = floor(position.x() - PLAYER_HALF_WIDTH);
        int maxX = floor(position.x() + PLAYER_HALF_WIDTH - 1.0E-9D);
        int minY = floor(position.y());
        int maxY = floor(position.y() + PLAYER_HEIGHT - 1.0E-9D);
        int minZ = floor(position.z() - PLAYER_HALF_WIDTH);
        int maxZ = floor(position.z() + PLAYER_HALF_WIDTH - 1.0E-9D);
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (collision.isFullBlock(x, y, z)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean hasSupportingBlock(WorldPosition position, CollisionSnapshot collision) {
        int y = floor(position.y() - 0.01D);
        return collision.isFullBlock(floor(position.x()), y, floor(position.z()));
    }

    private static int floor(double value) {
        int integer = (int) value;
        return value < integer ? integer - 1 : integer;
    }
}
