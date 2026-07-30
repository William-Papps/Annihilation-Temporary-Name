package me.jadehypixel.annihilation.classes.impl.scout;

import org.bukkit.util.Vector;

import java.util.Objects;
/**
 * Applies the owner-calibrated pull profile behind a deterministic boundary. Shotbow does not
 * publish its velocity constants, so these values are configurable rather than canonical data.
 */
final class ScoutGrapplePhysics {
    private ScoutGrapplePhysics() {
    }

    static Vector launchVelocity(
            Vector playerPosition,
            Vector hookPosition,
            Vector currentVelocity,
            ScoutPhysicsSettings settings
    ) {
        Vector pull = Objects.requireNonNull(hookPosition, "hookPosition").clone()
                .subtract(Objects.requireNonNull(playerPosition, "playerPosition"));
        ScoutPhysicsSettings checked = Objects.requireNonNull(settings, "settings");
        double horizontalDistance = Math.hypot(pull.getX(), pull.getZ());
        double horizontalStrength = horizontalDistance <= 1.0E-12D
                ? 0.0D
                : checked.horizontalBasePull()
                + horizontalDistance * checked.horizontalDistanceScaling();
        double horizontalScale = horizontalDistance <= 1.0E-12D
                ? 0.0D : horizontalStrength / horizontalDistance;
        double vertical = checked.verticalBasePull()
                + (pull.getY() >= 0.0D
                ? pull.getY() * checked.positiveHeightScaling()
                : pull.getY() * checked.negativeHeightScaling());
        Vector launch = new Vector(
                pull.getX() * horizontalScale,
                vertical,
                pull.getZ() * horizontalScale);
        Vector momentum = Objects.requireNonNull(currentVelocity, "currentVelocity").clone()
                .multiply(checked.momentumMultiplier());
        preventOpposingHorizontalMomentum(pull, momentum);
        launch.add(momentum);
        clampHorizontal(launch, checked.maximumHorizontalSpeed());
        launch.setY(Math.max(
                -checked.maximumDownwardSpeed(),
                Math.min(checked.maximumUpwardSpeed(), launch.getY())));
        return launch;
    }

    private static void clampHorizontal(Vector launch, double maximum) {
        double horizontalSquared = launch.getX() * launch.getX()
                + launch.getZ() * launch.getZ();
        if (horizontalSquared <= maximum * maximum) {
            return;
        }
        double scale = maximum / Math.sqrt(horizontalSquared);
        launch.setX(launch.getX() * scale);
        launch.setZ(launch.getZ() * scale);
    }

    private static void preventOpposingHorizontalMomentum(Vector pull, Vector momentum) {
        Vector horizontalDirection = new Vector(pull.getX(), 0.0D, pull.getZ());
        if (horizontalDirection.lengthSquared() <= 1.0E-12D) {
            momentum.setX(0.0D);
            momentum.setZ(0.0D);
            return;
        }
        horizontalDirection.normalize();
        double alongHook = momentum.getX() * horizontalDirection.getX()
                + momentum.getZ() * horizontalDirection.getZ();
        if (alongHook < 0.0D) {
            momentum.subtract(horizontalDirection.multiply(alongHook));
        }
    }
}
