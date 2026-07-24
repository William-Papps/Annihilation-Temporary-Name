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
        double distance = pull.length();
        ScoutPhysicsSettings checked = Objects.requireNonNull(settings, "settings");
        double upwardDifference = Math.max(0.0D, pull.getY());
        Vector launch = new Vector(
                pull.getX() * checked.horizontalMultiplier(),
                pull.getY() * checked.verticalDifferenceMultiplier()
                        + upwardDifference * checked.upwardDifferenceBonusMultiplier()
                        + distance * checked.distanceVerticalMultiplier()
                        + checked.verticalBoost(),
                pull.getZ() * checked.horizontalMultiplier());
        launch.add(Objects.requireNonNull(currentVelocity, "currentVelocity").clone()
                .multiply(checked.momentumMultiplier()));
        if (launch.lengthSquared() > checked.maximumSpeed() * checked.maximumSpeed()) {
            launch.normalize().multiply(checked.maximumSpeed());
        }
        return launch;
    }
}
