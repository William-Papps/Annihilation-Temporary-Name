package me.jadehypixel.annihilation.map;

/** Inclusive block-aligned region. Multiple regions can describe irregular maps. */
public record MapRegion(
        int minimumX,
        int maximumX,
        int minimumY,
        int maximumY,
        int minimumZ,
        int maximumZ
) {
    public MapRegion {
        if (minimumX > maximumX || minimumY > maximumY || minimumZ > maximumZ) {
            throw new IllegalArgumentException("Map region minimums cannot exceed maximums");
        }
    }

    public static MapRegion verticalColumn(
            int minimumX,
            int maximumX,
            int minimumZ,
            int maximumZ
    ) {
        return new MapRegion(
                Math.min(minimumX, maximumX),
                Math.max(minimumX, maximumX),
                Integer.MIN_VALUE,
                Integer.MAX_VALUE,
                Math.min(minimumZ, maximumZ),
                Math.max(minimumZ, maximumZ));
    }

    public boolean contains(int x, int y, int z) {
        return x >= minimumX && x <= maximumX
                && y >= minimumY && y <= maximumY
                && z >= minimumZ && z <= maximumZ;
    }
}
