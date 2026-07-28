package me.jadehypixel.annihilation.rank;

import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public interface RankPlayerDirectory {
    Optional<RankPlayer> find(String query);

    Collection<String> knownNames();

    record RankPlayer(UUID playerId, String name, Optional<Player> onlinePlayer) {
        public RankPlayer {
            Objects.requireNonNull(playerId, "playerId");
            name = Objects.requireNonNull(name, "name").trim();
            if (name.isEmpty()) {
                throw new IllegalArgumentException("Player name cannot be blank");
            }
            Objects.requireNonNull(onlinePlayer, "onlinePlayer");
        }

        public static RankPlayer online(Player player) {
            Player checked = Objects.requireNonNull(player, "player");
            return new RankPlayer(
                    checked.getUniqueId(), checked.getName(), Optional.of(checked));
        }
    }
}
