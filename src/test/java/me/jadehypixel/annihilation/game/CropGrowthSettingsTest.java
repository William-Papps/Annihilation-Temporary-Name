package me.jadehypixel.annihilation.game;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CropGrowthSettingsTest {
    @Test
    void acceleratesOnlyTheExplicitCropSet() {
        CropGrowthSettings settings = new CropGrowthSettings(
                0.5D, Set.of(Material.WHEAT, Material.CARROTS));

        assertTrue(settings.accelerates(Material.WHEAT));
        assertTrue(settings.accelerates(Material.CARROTS));
        assertFalse(settings.accelerates(Material.NETHER_WART));
        assertFalse(settings.accelerates(Material.OAK_SAPLING));
    }

    @Test
    void rejectsInvalidProbability() {
        assertThrows(IllegalArgumentException.class, () ->
                new CropGrowthSettings(1.01D, Set.of(Material.WHEAT)));
    }
}
