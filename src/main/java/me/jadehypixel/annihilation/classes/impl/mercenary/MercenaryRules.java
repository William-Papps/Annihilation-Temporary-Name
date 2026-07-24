package me.jadehypixel.annihilation.classes.impl.mercenary;

import org.bukkit.inventory.ItemStack;

import java.util.Arrays;

final class MercenaryRules {
    private MercenaryRules() {
    }

    static boolean isFullyInvisible(boolean entityInvisible, boolean potionInvisible, ItemStack[] armor) {
        if (entityInvisible && !potionInvisible) {
            return true;
        }
        return potionInvisible && Arrays.stream(armor)
                .allMatch(item -> item == null || item.getType().isAir());
    }
}
