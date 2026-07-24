package me.jadehypixel.annihilation.resource;

import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * Prepares the direct-inventory reward for one regenerating map log.
 */
@FunctionalInterface
public interface LogRewardHandler {
    int prepareAmount(Player player, Material sourceLog, int baseAmount);
}
