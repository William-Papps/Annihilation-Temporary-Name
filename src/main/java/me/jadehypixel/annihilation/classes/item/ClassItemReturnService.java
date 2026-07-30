package me.jadehypixel.annihilation.classes.item;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/** Delivers an exact class item to inventory or durable overflow storage. */
@FunctionalInterface
public interface ClassItemReturnService {
    void returnItem(
            UUID ownerId,
            ItemStack item,
            String sourceId,
            String matchId);
}
