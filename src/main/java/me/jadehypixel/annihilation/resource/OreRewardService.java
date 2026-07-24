package me.jadehypixel.annihilation.resource;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.PlayerClassService;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Delivers the central map ore reward after giving the active class one focused extension point.
 */
public final class OreRewardService {
    private final PlayerClassService players;
    private final Map<ClassId, OreRewardHandler> handlers = new HashMap<>();

    public OreRewardService(PlayerClassService players) {
        this.players = Objects.requireNonNull(players, "players");
    }

    public void register(ClassId classId, OreRewardHandler handler) {
        ClassId checkedId = Objects.requireNonNull(classId, "classId");
        OreRewardHandler previous = handlers.putIfAbsent(
                checkedId, Objects.requireNonNull(handler, "handler"));
        if (previous != null) {
            throw new IllegalArgumentException("Duplicate ore reward handler: " + checkedId);
        }
    }

    public OreRewardDelivery award(
            Player player,
            Material sourceOre,
            Material baseReward,
            int baseAmount
    ) {
        Player checkedPlayer = Objects.requireNonNull(player, "player");
        Material checkedSource = Objects.requireNonNull(sourceOre, "sourceOre");
        OreRewardPlan plan = OreRewardPlan.of(baseReward, baseAmount);
        OreRewardHandler handler = players.active(checkedPlayer.getUniqueId())
                .map(handlers::get)
                .orElse(null);
        if (handler != null) {
            plan = Objects.requireNonNull(
                    handler.prepare(checkedPlayer, checkedSource, plan),
                    "ore reward handler result");
        }

        Map<Material, Integer> received = new LinkedHashMap<>();
        plan.rewards().forEach((material, amount) -> {
            ItemStack reward = new ItemStack(material, amount);
            int leftover = checkedPlayer.getInventory().addItem(reward).values().stream()
                    .mapToInt(ItemStack::getAmount)
                    .sum();
            received.put(material, amount - leftover);
        });
        OreRewardDelivery delivery = new OreRewardDelivery(received);
        if (handler != null) {
            handler.afterDelivery(checkedPlayer, checkedSource, delivery);
        }
        return delivery;
    }
}
