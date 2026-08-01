package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.classes.item.ClassItemDefinition;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Prevents a portal class change from adding a passive starter tool or armor
 * piece when the player already owns a stronger equivalent. Ability equipment
 * deliberately remains outside this rule and is always supplied by its kit.
 */
final class StarterGearReplacementPolicy {
    private StarterGearReplacementPolicy() {
    }

    static boolean shouldIssue(
            ClassItemDefinition entry,
            Iterable<ItemStack> existingItems
    ) {
        ClassItemDefinition checkedEntry = Objects.requireNonNull(entry, "entry");
        if (!checkedEntry.policy().usableHands().isEmpty()) {
            return true;
        }
        Material supplied = Material.matchMaterial(checkedEntry.materialKey());
        if (supplied == null) {
            return true;
        }
        GearCategory category = GearCategory.of(supplied);
        if (category == null) {
            return true;
        }
        int suppliedStrength = category.strength(supplied);
        return !hasStrongerEquivalent(
                Objects.requireNonNull(existingItems, "existingItems"),
                category,
                suppliedStrength);
    }

    private static boolean hasStrongerEquivalent(
            Iterable<ItemStack> items,
            GearCategory category,
            int suppliedStrength
    ) {
        for (ItemStack item : items) {
            if (item == null || item.getType().isAir()
                    || GearCategory.of(item.getType()) != category) {
                continue;
            }
            if (category.strength(item.getType()) > suppliedStrength) {
                return true;
            }
        }
        return false;
    }

    private enum GearCategory {
        SWORD,
        PICKAXE,
        AXE,
        SHOVEL,
        HELMET,
        CHESTPLATE,
        LEGGINGS,
        BOOTS;

        private static GearCategory of(Material material) {
            String name = material.name();
            for (GearCategory category : values()) {
                if (name.endsWith("_" + category.name())) {
                    return category;
                }
            }
            return null;
        }

        private int strength(Material material) {
            String name = material.name();
            if (name.startsWith("WOODEN_") || name.startsWith("LEATHER_")) {
                return 1;
            }
            if (name.startsWith("GOLDEN_") || name.startsWith("CHAINMAIL_")) {
                return 2;
            }
            if (name.startsWith("STONE_")) {
                return 3;
            }
            if (name.startsWith("IRON_")) {
                return 4;
            }
            if (name.startsWith("DIAMOND_")) {
                return 5;
            }
            if (name.startsWith("NETHERITE_")) {
                return 6;
            }
            return 0;
        }
    }
}
