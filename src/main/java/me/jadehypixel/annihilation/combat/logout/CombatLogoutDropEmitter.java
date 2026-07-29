package me.jadehypixel.annihilation.combat.logout;

import me.jadehypixel.annihilation.game.rejoin.PlayerStateSnapshot;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/** Emits the canonical snapshot's eligible items exactly once. */
final class CombatLogoutDropEmitter {
    private final Predicate<ItemStack> droppable;

    CombatLogoutDropEmitter(Predicate<ItemStack> droppable) {
        this.droppable = Objects.requireNonNull(
                droppable, "droppable");
    }

    void emit(PlayerStateSnapshot snapshot, Location location) {
        List<ItemStack> items = new ArrayList<>();
        add(items, snapshot.storageContents());
        add(items, snapshot.armorContents());
        ItemStack offhand = snapshot.offhand();
        if (!empty(offhand) && droppable.test(offhand)) {
            items.add(offhand.clone());
        }
        for (ItemStack item : items) {
            location.getWorld().dropItem(
                    location.clone().add(0.0D, 0.75D, 0.0D),
                    item,
                    dropped -> {
                        double angle = Math.random() * Math.PI * 2.0D;
                        dropped.setVelocity(new Vector(
                                Math.cos(angle) * 0.18D,
                                0.22D,
                                Math.sin(angle) * 0.18D));
                    });
        }
    }

    private void add(List<ItemStack> target, ItemStack[] source) {
        for (ItemStack item : source) {
            if (!empty(item) && droppable.test(item)) {
                target.add(item.clone());
            }
        }
    }

    private static boolean empty(ItemStack item) {
        return item == null
                || item.getType().isAir()
                || item.getAmount() <= 0;
    }
}
