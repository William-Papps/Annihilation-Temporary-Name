package me.jadehypixel.annihilation.map.setup;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.Objects;

/** Safety checks shared by all player-position map anchors. */
public final class MapSetupRules {
    private MapSetupRules() {
    }

    public static boolean isSafeStandingLocation(Location location) {
        Location checked = Objects.requireNonNull(location, "location");
        World world = checked.getWorld();
        if (world == null
                || checked.getBlockY() <= world.getMinHeight()
                || checked.getBlockY() + 1 >= world.getMaxHeight()) {
            return false;
        }
        Block feet = world.getBlockAt(
                checked.getBlockX(), checked.getBlockY(), checked.getBlockZ());
        Block head = feet.getRelative(0, 1, 0);
        Block floor = feet.getRelative(0, -1, 0);
        return hasSafeStandingSpace(
                floor.getType().isSolid() && !floor.isPassable(),
                feet.isPassable(),
                head.isPassable());
    }

    static boolean hasSafeStandingSpace(
            boolean floorSupportsPlayer,
            boolean feetPassable,
            boolean headPassable
    ) {
        return floorSupportsPlayer && feetPassable && headPassable;
    }
}
