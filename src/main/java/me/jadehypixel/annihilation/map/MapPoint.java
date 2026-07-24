package me.jadehypixel.annihilation.map;

/** A world-independent point in a configured Annihilation map. */
public record MapPoint(double x, double y, double z) {
    public MapPoint {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Map point coordinates must be finite");
        }
    }
}
