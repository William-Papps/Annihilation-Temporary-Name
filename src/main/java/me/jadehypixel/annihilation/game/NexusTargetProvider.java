package me.jadehypixel.annihilation.game;

import org.bukkit.entity.Player;

import java.util.List;

@FunctionalInterface
public interface NexusTargetProvider {
    List<NexusTarget> targets(Player player);

    static NexusTargetProvider empty() {
        return player -> List.of();
    }
}
