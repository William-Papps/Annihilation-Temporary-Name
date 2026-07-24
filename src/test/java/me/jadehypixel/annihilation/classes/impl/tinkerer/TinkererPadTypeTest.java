package me.jadehypixel.annihilation.classes.impl.tinkerer;

import org.bukkit.Material;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TinkererPadTypeTest {
    private final TinkererSettings settings = new TinkererSettings(
            45, 45, 20, 20, 15, 1);

    @Test
    void mapsEveryCurrentPadAndExcludesObsoleteIronLaunchPad() {
        assertEquals(TinkererPadType.REDSTONE,
                TinkererPadType.fromBase(Material.REDSTONE_BLOCK).orElseThrow());
        assertEquals(TinkererPadType.COAL,
                TinkererPadType.fromBase(Material.COAL_BLOCK).orElseThrow());
        assertEquals(TinkererPadType.DIAMOND,
                TinkererPadType.fromBase(Material.DIAMOND_BLOCK).orElseThrow());
        assertEquals(TinkererPadType.GOLD,
                TinkererPadType.fromBase(Material.GOLD_BLOCK).orElseThrow());
        assertEquals(TinkererPadType.EMERALD,
                TinkererPadType.fromBase(Material.EMERALD_BLOCK).orElseThrow());
        assertTrue(TinkererPadType.fromBase(Material.IRON_BLOCK).isEmpty());
    }

    @Test
    void exposesOfficialEffectsDurationsAndFragmentMaterials() {
        assertPad(TinkererPadType.REDSTONE, PotionEffectType.SPEED, 0, 45, Material.REDSTONE);
        assertPad(TinkererPadType.COAL, PotionEffectType.HASTE, 0, 45, Material.COAL);
        assertPad(TinkererPadType.DIAMOND, PotionEffectType.SPEED, 1, 20, Material.DIAMOND);
        assertPad(TinkererPadType.GOLD, PotionEffectType.HASTE, 1, 20, Material.GOLD_INGOT);
        assertPad(TinkererPadType.EMERALD, PotionEffectType.ABSORPTION, 0, 15, Material.EMERALD);
    }

    private void assertPad(
            TinkererPadType type,
            PotionEffectType effect,
            int amplifier,
            int seconds,
            Material fragment
    ) {
        assertEquals(effect, type.effectType());
        assertEquals(amplifier, type.amplifier());
        assertEquals(seconds, type.durationSeconds(settings));
        assertEquals(fragment, type.fragmentMaterial());
    }
}
