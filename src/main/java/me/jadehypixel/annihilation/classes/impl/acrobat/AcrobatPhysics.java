package me.jadehypixel.annihilation.classes.impl.acrobat;

import org.bukkit.util.Vector;

import java.util.Objects;

final class AcrobatPhysics {
    private static final double DIRECTION_EPSILON = 1.0E-12D;

    private AcrobatPhysics() {
    }

    static Vector launchVelocity(
            Vector lookDirection,
            double horizontalVelocity,
            double verticalVelocity
    ) {
        Vector checked = Objects.requireNonNull(lookDirection, "lookDirection");
        requireFiniteNonNegative(horizontalVelocity, "horizontalVelocity");
        requireFiniteNonNegative(verticalVelocity, "verticalVelocity");

        Vector direction = checked.clone();
        if (direction.lengthSquared() > DIRECTION_EPSILON) {
            direction.normalize();
        }
        return new Vector(
                direction.getX() * horizontalVelocity,
                verticalVelocity,
                direction.getZ() * horizontalVelocity);
    }

    private static void requireFiniteNonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0D) {
            throw new IllegalArgumentException(name + " must be finite and non-negative");
        }
    }
}
