package me.jadehypixel.annihilation.portal;

import org.bukkit.Location;

import java.util.Objects;

/** Inclusive block-aligned region in one named world. */
public record BlockBox(
        String worldName,
        int minimumX,
        int maximumX,
        int minimumY,
        int maximumY,
        int minimumZ,
        int maximumZ
) {
    public BlockBox {
        worldName = requireText(worldName);
        if (minimumX > maximumX || minimumY > maximumY || minimumZ > maximumZ) {
            throw new IllegalArgumentException("Block box minimum exceeds maximum");
        }
    }

    public boolean contains(Location location) {
        return location.getWorld() != null
                && location.getWorld().getName().equals(worldName)
                && contains(location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    public boolean contains(int x, int y, int z) {
        return x >= minimumX && x <= maximumX
                && y >= minimumY && y <= maximumY
                && z >= minimumZ && z <= maximumZ;
    }

    private static String requireText(String value) {
        String checked = Objects.requireNonNull(value, "worldName").trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException("World name cannot be blank");
        }
        return checked;
    }
}
