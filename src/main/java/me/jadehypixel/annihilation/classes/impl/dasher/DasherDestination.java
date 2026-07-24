package me.jadehypixel.annihilation.classes.impl.dasher;

import org.bukkit.Location;

import java.util.Objects;

record DasherDestination(Location previewBlock, Location landing, double distance) {
    DasherDestination {
        previewBlock = Objects.requireNonNull(previewBlock, "previewBlock").clone();
        landing = Objects.requireNonNull(landing, "landing").clone();
        if (!Double.isFinite(distance) || distance < 0.0D) {
            throw new IllegalArgumentException("distance must be finite and non-negative");
        }
    }

    @Override
    public Location previewBlock() {
        return previewBlock.clone();
    }

    @Override
    public Location landing() {
        return landing.clone();
    }
}
