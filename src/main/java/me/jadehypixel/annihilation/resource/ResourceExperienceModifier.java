package me.jadehypixel.annihilation.resource;

import org.bukkit.entity.Player;

/** Supplies one multiplicative adjustment to experience earned from map resources. */
@FunctionalInterface
public interface ResourceExperienceModifier {
    double multiplier(Player player);
}
