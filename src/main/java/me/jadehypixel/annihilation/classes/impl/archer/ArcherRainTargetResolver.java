package me.jadehypixel.annihilation.classes.impl.archer;

import org.bukkit.Location;
import org.bukkit.entity.Player;

@FunctionalInterface
interface ArcherRainTargetResolver {
    Location resolve(Player player, double maximumRange);
}
