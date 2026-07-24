package me.jadehypixel.annihilation.classes.impl.mercenary;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MercenaryRulesTest {
    @Test
    void rejectsVanishAndUnarmoredInvisibilityButAllowsVisibleArmor() {
        ItemStack[] noArmor = new ItemStack[4];
        ItemStack[] visibleArmor = {null, new ItemStack(Material.IRON_CHESTPLATE), null, null};

        assertTrue(MercenaryRules.isFullyInvisible(true, false, noArmor));
        assertTrue(MercenaryRules.isFullyInvisible(false, true, noArmor));
        assertFalse(MercenaryRules.isFullyInvisible(false, true, visibleArmor));
        assertFalse(MercenaryRules.isFullyInvisible(false, false, noArmor));
    }
}
