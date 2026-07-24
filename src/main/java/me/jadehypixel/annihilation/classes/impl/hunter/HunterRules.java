package me.jadehypixel.annihilation.classes.impl.hunter;

import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class HunterRules {
    private HunterRules() {
    }

    static List<Offset> footprintOffsets(int radius) {
        if (radius < 0) {
            throw new IllegalArgumentException("radius cannot be negative");
        }
        List<Offset> offsets = new ArrayList<>((radius * 2 + 1) * (radius * 2 + 1));
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                offsets.add(new Offset(x, z));
            }
        }
        return List.copyOf(offsets);
    }

    static boolean withinRadius(double distanceSquared, double radius) {
        if (!Double.isFinite(distanceSquared) || distanceSquared < 0.0D) {
            throw new IllegalArgumentException("distanceSquared must be finite and non-negative");
        }
        if (!Double.isFinite(radius) || radius <= 0.0D) {
            throw new IllegalArgumentException("radius must be finite and positive");
        }
        return distanceSquared <= radius * radius;
    }

    static Vector knockback(Vector awayDirection, double horizontal, double vertical) {
        Vector horizontalDirection = Objects.requireNonNull(
                        awayDirection, "awayDirection")
                .clone()
                .setY(0.0D);
        if (!Double.isFinite(horizontal) || horizontal < 0.0D
                || !Double.isFinite(vertical) || vertical < 0.0D) {
            throw new IllegalArgumentException("Knockback values must be finite and non-negative");
        }
        if (horizontalDirection.lengthSquared() == 0.0D) {
            horizontalDirection.setZ(1.0D);
        } else {
            horizontalDirection.normalize();
        }
        return horizontalDirection.multiply(horizontal).setY(vertical);
    }

    record Offset(int x, int z) {
    }
}
