package me.jadehypixel.annihilation.targeting;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.Optional;

/** Resolves a player under the caller's crosshair without making team decisions. */
@FunctionalInterface
public interface PlayerTargetResolver {
    Optional<Player> findTarget(Player player, int rangeBlocks);

    static PlayerTargetResolver lineOfSight() {
        return (player, rangeBlocks) -> {
            Entity target = player.getTargetEntity(rangeBlocks, false);
            return target instanceof Player targetPlayer
                    ? Optional.of(targetPlayer)
                    : Optional.empty();
        };
    }
}
