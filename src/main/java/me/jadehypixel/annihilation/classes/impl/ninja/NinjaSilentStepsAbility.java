package me.jadehypixel.annihilation.classes.impl.ninja;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class NinjaSilentStepsAbility {
    private final Map<UUID, Boolean> previousSilentState = new HashMap<>();

    void onEquip(Player player) {
        Player checked = Objects.requireNonNull(player, "player");
        previousSilentState.putIfAbsent(checked.getUniqueId(), checked.isSilent());
        checked.setSilent(true);
    }

    void onUnequip(UUID playerId) {
        Boolean previous = previousSilentState.remove(
                Objects.requireNonNull(playerId, "playerId"));
        Player player = Bukkit.getPlayer(playerId);
        if (previous != null && player != null && player.isSilent()) {
            player.setSilent(previous);
        }
    }

    void onRoundEnd() {
        for (UUID playerId : java.util.List.copyOf(previousSilentState.keySet())) {
            onUnequip(playerId);
        }
        previousSilentState.clear();
    }
}
