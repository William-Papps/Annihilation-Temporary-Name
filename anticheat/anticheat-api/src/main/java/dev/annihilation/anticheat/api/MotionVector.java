package dev.annihilation.anticheat.api;

public record MotionVector(double x, double y, double z) {
    public static final MotionVector ZERO = new MotionVector(0.0D, 0.0D, 0.0D);

    public MotionVector {
        requireFinite(x, "x");
        requireFinite(y, "y");
        requireFinite(z, "z");
    }

    public MotionVector add(MotionVector other) {
        return new MotionVector(x + other.x, y + other.y, z + other.z);
    }

    public MotionVector multiply(double factor) {
        requireFinite(factor, "factor");
        return new MotionVector(x * factor, y * factor, z * factor);
    }

    public double lengthSquared() {
        return x * x + y * y + z * z;
    }

    private static void requireFinite(double value, String field) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(field + " must be finite");
        }
    }
}
