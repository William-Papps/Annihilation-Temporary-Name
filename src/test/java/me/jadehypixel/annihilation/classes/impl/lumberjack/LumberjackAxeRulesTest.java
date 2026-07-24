package me.jadehypixel.annihilation.classes.impl.lumberjack;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LumberjackAxeRulesTest {
    private final LumberjackSettings settings = LumberjackSettings.from(
            new ClassConfig(OfficialClassIds.LUMBERJACK, ignored -> null));

    @Test
    void recognizesEveryCurrentAxeButNotOtherTools() {
        assertTrue(LumberjackAxeRules.isAxe(Material.WOODEN_AXE));
        assertTrue(LumberjackAxeRules.isAxe(Material.COPPER_AXE));
        assertTrue(LumberjackAxeRules.isAxe(Material.NETHERITE_AXE));
        assertFalse(LumberjackAxeRules.isAxe(Material.WOODEN_SWORD));
    }

    @Test
    void mapsPublishedAxeTiersToArmorDamage() {
        assertEquals(3, LumberjackAxeRules.armorDamage(Material.WOODEN_AXE, settings));
        assertEquals(3, LumberjackAxeRules.armorDamage(Material.GOLDEN_AXE, settings));
        assertEquals(6, LumberjackAxeRules.armorDamage(Material.STONE_AXE, settings));
        assertEquals(9, LumberjackAxeRules.armorDamage(Material.IRON_AXE, settings));
        assertEquals(12, LumberjackAxeRules.armorDamage(Material.DIAMOND_AXE, settings));
        assertEquals(12, LumberjackAxeRules.armorDamage(Material.NETHERITE_AXE, settings));
    }

    @Test
    void leavesNewCopperTierDisabledUntilShotbowPublishesAValue() {
        assertEquals(0, LumberjackAxeRules.armorDamage(Material.COPPER_AXE, settings));
    }
}
