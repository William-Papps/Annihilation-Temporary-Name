package me.jadehypixel.annihilation.classes.impl.assassin;

import org.bukkit.util.Vector;

import java.util.Objects;

final class AssassinLeapPhysics {
    private static final double DIRECTION_EPSILON = 1.0E-12D;

    private AssassinLeapPhysics() {
    }

    static Vector launchVelocity(
            Vector lookDirection,
            double horizontalVelocity,
            double baseVerticalVelocity,
            double upwardLookContribution
    ) {
        Vector direction = Objects.requireNonNull(lookDirection, "lookDirection").clone();
        requireFiniteNonNegative(horizontalVelocity, "horizontalVelocity");
        requireFiniteNonNegative(baseVerticalVelocity, "baseVerticalVelocity");
        requireFiniteNonNegative(upwardLookContribution, "upwardLookContribution");
        if (direction.lengthSquared() > DIRECTION_EPSILON) {
            direction.normalize();
        }
        return new Vector(
                direction.getX() * horizontalVelocity,
                baseVerticalVelocity + Math.max(0.0D, direction.getY()) * upwardLookContribution,
                direction.getZ() * horizontalVelocity);
    }

    private static void requireFiniteNonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0D) {
            throw new IllegalArgumentException(name + " must be finite and non-negative");
        }
    }
}
