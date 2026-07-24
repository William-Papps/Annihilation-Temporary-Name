package me.jadehypixel.annihilation.presentation;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Immutable, validated item presentation used by menus and future configured loadouts. */
public record ConfiguredItemDefinition(
        Material material,
        int amount,
        Component displayName,
        List<Component> lore,
        Map<Enchantment, Integer> enchantments,
        boolean unbreakable,
        Integer customModelData,
        boolean glint,
        boolean hideTooltip,
        List<ItemFlag> flags,
        String action) {

    public ConfiguredItemDefinition {
        Objects.requireNonNull(material, "material");
        if (material.isAir()) {
            throw new IllegalArgumentException("Configured item material cannot be air");
        }
        if (amount < 1 || amount > material.getMaxStackSize()) {
            throw new IllegalArgumentException("Configured item amount must be from 1 to "
                    + material.getMaxStackSize());
        }
        Objects.requireNonNull(displayName, "displayName");
        lore = List.copyOf(Objects.requireNonNull(lore, "lore"));
        enchantments = Map.copyOf(Objects.requireNonNull(enchantments, "enchantments"));
        flags = List.copyOf(Objects.requireNonNull(flags, "flags"));
        action = Objects.requireNonNull(action, "action").trim();
        if (customModelData != null && customModelData < 0) {
            throw new IllegalArgumentException("Custom model data cannot be negative");
        }
        enchantments.forEach((enchantment, level) -> {
            Objects.requireNonNull(enchantment, "enchantment");
            if (level == null || level < 1) {
                throw new IllegalArgumentException("Enchantment levels must be positive");
            }
        });
    }
}
