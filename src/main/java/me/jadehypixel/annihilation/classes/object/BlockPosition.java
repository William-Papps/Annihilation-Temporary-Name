package me.jadehypixel.annihilation.classes.object;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.Objects;
import java.util.UUID;

public record BlockPosition(UUID worldId, int x, int y, int z) {
    public BlockPosition {
        worldId = Objects.requireNonNull(worldId, "worldId");
    }

    public static BlockPosition from(Location location) {
        Location checked = Objects.requireNonNull(location, "location");
        World world = checked.getWorld();
        if (world == null) {
            throw new IllegalArgumentException("Location has no world");
        }
        return new BlockPosition(world.getUID(), checked.getBlockX(), checked.getBlockY(), checked.getBlockZ());
    }
}
