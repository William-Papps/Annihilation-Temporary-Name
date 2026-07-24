package me.jadehypixel.annihilation.progression;

import org.bukkit.entity.Player;

/**
 * Awards the standalone plugin's equivalent of Shotbow XP for class support actions.
 */
@FunctionalInterface
public interface AnnihilationXpService {
    void award(Player player, int amount, String reason);

    static AnnihilationXpService none() {
        return (player, amount, reason) -> {
        };
    }
}
