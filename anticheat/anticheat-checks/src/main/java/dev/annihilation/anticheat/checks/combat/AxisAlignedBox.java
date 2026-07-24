package dev.annihilation.anticheat.checks.combat;

public record AxisAlignedBox(double minX, double minY, double minZ,
                             double maxX, double maxY, double maxZ) {
    public AxisAlignedBox {
        if (!finite(minX, minY, minZ, maxX, maxY, maxZ)
                || minX > maxX || minY > maxY || minZ > maxZ) {
            throw new IllegalArgumentException("invalid axis-aligned box");
        }
    }

    private static boolean finite(double... values) {
        for (double value : values) if (!Double.isFinite(value)) return false;
        return true;
    }
}
