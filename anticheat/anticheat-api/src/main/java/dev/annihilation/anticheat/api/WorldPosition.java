package dev.annihilation.anticheat.api;

import java.util.Objects;

public record WorldPosition(WorldKey world, double x, double y, double z, float yaw, float pitch) {
    private static final double MAX_COORDINATE = 30_000_000.0D;

    public WorldPosition {
        Objects.requireNonNull(world, "world");
        requireCoordinate(x, "x");
        requireCoordinate(y, "y");
        requireCoordinate(z, "z");
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            throw new IllegalArgumentException("rotation must be finite");
        }
    }

    public double distanceSquared(WorldPosition other) {
        Objects.requireNonNull(other, "other");
        if (!world.equals(other.world)) {
            return Double.POSITIVE_INFINITY;
        }
        double dx = x - other.x;
        double dy = y - other.y;
        double dz = z - other.z;
        return dx * dx + dy * dy + dz * dz;
    }

    private static void requireCoordinate(double value, String field) {
        if (!Double.isFinite(value) || Math.abs(value) > MAX_COORDINATE) {
            throw new IllegalArgumentException(field + " is outside the supported finite world range");
        }
    }
}
