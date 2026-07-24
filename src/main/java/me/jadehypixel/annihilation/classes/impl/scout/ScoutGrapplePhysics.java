package me.jadehypixel.annihilation.classes.impl.scout;

import org.bukkit.util.Vector;

import java.util.Objects;
import java.util.Optional;

/**
 * Preserves the prototype's tuned pull curve behind a testable boundary. Shotbow does not publish
 * its velocity constants, so these values are implementation estimates rather than canonical data.
 */
final class ScoutGrapplePhysics {
    private ScoutGrapplePhysics() {
    }

    static Optional<Vector> launchVelocity(
            Vector playerPosition,
            Vector hookPosition,
            Vector currentVelocity
    ) {
        Vector origin = Objects.requireNonNull(playerPosition, "playerPosition").clone()
                .add(new Vector(0.0D, 0.35D, 0.0D));
        Vector pull = Objects.requireNonNull(hookPosition, "hookPosition").clone().subtract(origin);
        double distance = pull.length();
        if (distance < 1.0D) {
            return Optional.empty();
        }

        double yDifference = pull.getY();
        Vector horizontal = new Vector(pull.getX(), 0.0D, pull.getZ());
        double horizontalDistance = horizontal.length();
        Vector launch = new Vector();
        if (horizontalDistance > 0.15D) {
            double horizontalSpeed = Math.min(2.55D, 0.85D + horizontalDistance * 0.105D);
            launch.add(horizontal.normalize().multiply(horizontalSpeed));
        }

        double verticalSpeed = 0.24D + Math.max(0.0D, yDifference) * 0.075D + distance * 0.010D;
        double verticalCap = 1.05D;
        if (yDifference > 2.5D) {
            verticalSpeed = Math.max(verticalSpeed, 0.58D + yDifference * 0.115D);
            verticalCap = 1.45D;
        }
        if (yDifference < -1.0D) {
            verticalSpeed = Math.max(0.12D, 0.22D + yDifference * 0.018D);
        }
        launch.setY(Math.min(verticalCap, verticalSpeed));

        Vector existing = Objects.requireNonNull(currentVelocity, "currentVelocity").clone();
        return Optional.of(existing.multiply(0.18D).add(launch.multiply(0.82D)));
    }
}
