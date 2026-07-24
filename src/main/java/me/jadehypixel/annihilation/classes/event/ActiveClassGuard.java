package me.jadehypixel.annihilation.classes.event;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.PlayerClassService;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.UUID;

public final class ActiveClassGuard {
    private final PlayerClassService players;

    public ActiveClassGuard(PlayerClassService players) {
        this.players = Objects.requireNonNull(players, "players");
    }

    public boolean isActive(Player player, ClassId classId) {
        return isActive(Objects.requireNonNull(player, "player").getUniqueId(), classId);
    }

    public boolean isActive(UUID playerId, ClassId classId) {
        return players.active(Objects.requireNonNull(playerId, "playerId"))
                .filter(Objects.requireNonNull(classId, "classId")::equals)
                .isPresent();
    }
}
