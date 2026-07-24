package me.jadehypixel.annihilation.resource;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.PlayerClassService;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Keeps map-log regeneration authoritative while allowing one active class to
 * modify the direct inventory yield.
 */
public final class LogRewardService {
    private final PlayerClassService players;
    private final Map<ClassId, LogRewardHandler> handlers = new HashMap<>();

    public LogRewardService(PlayerClassService players) {
        this.players = Objects.requireNonNull(players, "players");
    }

    public void register(ClassId classId, LogRewardHandler handler) {
        ClassId checkedId = Objects.requireNonNull(classId, "classId");
        LogRewardHandler previous = handlers.putIfAbsent(
                checkedId, Objects.requireNonNull(handler, "handler"));
        if (previous != null) {
            throw new IllegalArgumentException("Duplicate log reward handler: " + checkedId);
        }
    }

    public int award(Player player, Material sourceLog, int baseAmount) {
        Player checkedPlayer = Objects.requireNonNull(player, "player");
        Material checkedLog = Objects.requireNonNull(sourceLog, "sourceLog");
        if (checkedLog.isAir()) {
            throw new IllegalArgumentException("sourceLog cannot be air");
        }
        if (baseAmount <= 0) {
            throw new IllegalArgumentException("baseAmount must be positive");
        }

        LogRewardHandler handler = players.active(checkedPlayer.getUniqueId())
                .map(handlers::get)
                .orElse(null);
        int amount = handler == null
                ? baseAmount
                : handler.prepareAmount(checkedPlayer, checkedLog, baseAmount);
        if (amount <= 0) {
            throw new IllegalArgumentException("log reward handler must return a positive amount");
        }

        int leftover = checkedPlayer.getInventory()
                .addItem(new ItemStack(checkedLog, amount))
                .values()
                .stream()
                .mapToInt(ItemStack::getAmount)
                .sum();
        return amount - leftover;
    }
}
