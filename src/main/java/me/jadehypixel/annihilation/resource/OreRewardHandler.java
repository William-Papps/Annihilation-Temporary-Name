package me.jadehypixel.annihilation.resource;

import org.bukkit.Material;
import org.bukkit.entity.Player;

public interface OreRewardHandler {
    OreRewardPlan prepare(Player player, Material sourceOre, OreRewardPlan baseReward);

    default void afterDelivery(
            Player player,
            Material sourceOre,
            OreRewardDelivery delivery
    ) {
    }
}
