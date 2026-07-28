package me.jadehypixel.annihilation.classes.impl.scout;

import org.bukkit.util.BoundingBox;

import java.util.Collection;
import java.util.Objects;

/** Pure collision-shape rules for deciding whether a grapple contact face is allowed. */
final class ScoutGrappleSurfaceRules {
    private static final double EPSILON = 1.0E-7D;

    private ScoutGrappleSurfaceRules() {
    }

    static boolean isFullCube(Collection<BoundingBox> boxes) {
        Objects.requireNonNull(boxes, "boxes");
        if (boxes.size() != 1) {
            return false;
        }
        BoundingBox box = boxes.iterator().next();
        return close(box.getWidthX(), 1.0D)
                && close(box.getHeight(), 1.0D)
                && close(box.getWidthZ(), 1.0D);
    }

    static boolean allowsContact(
            double pointX,
            double pointY,
            double pointZ,
            Collection<BoundingBox> collisionBoxes
    ) {
        Objects.requireNonNull(collisionBoxes, "collisionBoxes");
        if (collisionBoxes.isEmpty()) {
            return false;
        }
        if (!isFullCube(collisionBoxes)) {
            return true;
        }
        BoundingBox cube = collisionBoxes.iterator().next();
        double xFaceDistance = nearestFaceDistance(
                pointX, cube.getMinX(), cube.getMaxX());
        double yFaceDistance = nearestFaceDistance(
                pointY, cube.getMinY(), cube.getMaxY());
        double zFaceDistance = nearestFaceDistance(
                pointZ, cube.getMinZ(), cube.getMaxZ());
        return yFaceDistance <= xFaceDistance + EPSILON
                && yFaceDistance <= zFaceDistance + EPSILON;
    }

    static double distanceSquared(
            double pointX,
            double pointY,
            double pointZ,
            BoundingBox box
    ) {
        Objects.requireNonNull(box, "box");
        double dx = distanceToInterval(pointX, box.getMinX(), box.getMaxX());
        double dy = distanceToInterval(pointY, box.getMinY(), box.getMaxY());
        double dz = distanceToInterval(pointZ, box.getMinZ(), box.getMaxZ());
        return dx * dx + dy * dy + dz * dz;
    }

    private static double nearestFaceDistance(double value, double minimum, double maximum) {
        return Math.min(Math.abs(value - minimum), Math.abs(value - maximum));
    }

    private static double distanceToInterval(double value, double minimum, double maximum) {
        if (value < minimum) {
            return minimum - value;
        }
        return value > maximum ? value - maximum : 0.0D;
    }

    private static boolean close(double first, double second) {
        return Math.abs(first - second) <= EPSILON;
    }
}
