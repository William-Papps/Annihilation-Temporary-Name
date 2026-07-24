package me.jadehypixel.annihilation.resource;

import org.bukkit.Location;

/** Receives a map-resource regeneration immediately before the resource block is restored. */
public interface ResourceRegenerationAware {
    void onResourceRegeneration(Location location);
}
