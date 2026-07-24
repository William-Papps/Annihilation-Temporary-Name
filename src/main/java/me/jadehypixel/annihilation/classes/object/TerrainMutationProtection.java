package me.jadehypixel.annihilation.classes.object;

import org.bukkit.Location;

import java.util.Objects;

/**
 * A round object that must not be overwritten by temporary class terrain.
 */
@FunctionalInterface
public interface TerrainMutationProtection {
    boolean isProtected(Location location);

    static TerrainMutationProtection none() {
        return ignored -> false;
    }

    default TerrainMutationProtection or(TerrainMutationProtection other) {
        TerrainMutationProtection checked = Objects.requireNonNull(other, "other");
        return location -> isProtected(location) || checked.isProtected(location);
    }
}
