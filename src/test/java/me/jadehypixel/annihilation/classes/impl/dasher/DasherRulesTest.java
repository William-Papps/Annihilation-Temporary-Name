package me.jadehypixel.annihilation.classes.impl.dasher;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DasherRulesTest {
    private final DasherSettings settings = new DasherSettings(
            5.0D, 20.0D, 10.0D, 15.0D, 1.0D, 2);

    @Test
    void acceptsOnlyTheCurrentInclusiveFiveToTwentyRange() {
        assertFalse(DasherRules.isDistanceAllowed(4.999D, settings));
        assertTrue(DasherRules.isDistanceAllowed(5.0D, settings));
        assertTrue(DasherRules.isDistanceAllowed(20.0D, settings));
        assertFalse(DasherRules.isDistanceAllowed(20.001D, settings));
        assertFalse(DasherRules.isDistanceAllowed(Double.NaN, settings));
    }

    @Test
    void assignsBoundaryDistancesToTheLowerPreviewBand() {
        assertEquals(Material.EMERALD_BLOCK, DasherRules.previewMaterial(5.0D, settings));
        assertEquals(Material.EMERALD_BLOCK, DasherRules.previewMaterial(10.0D, settings));
        assertEquals(Material.GOLD_BLOCK, DasherRules.previewMaterial(10.001D, settings));
        assertEquals(Material.GOLD_BLOCK, DasherRules.previewMaterial(15.0D, settings));
        assertEquals(Material.DIAMOND_BLOCK, DasherRules.previewMaterial(15.001D, settings));
        assertEquals(Material.DIAMOND_BLOCK, DasherRules.previewMaterial(20.0D, settings));
    }

    @Test
    void roundsActualPerBlockCooldownUpToWholeSeconds() {
        assertEquals(Duration.ofSeconds(5), DasherRules.cooldown(5.0D, settings));
        assertEquals(Duration.ofSeconds(9), DasherRules.cooldown(8.01D, settings));
        assertEquals(Duration.ofSeconds(20), DasherRules.cooldown(20.0D, settings));
        assertThrows(IllegalArgumentException.class,
                () -> DasherRules.cooldown(4.0D, settings));
    }

    @Test
    void rejectsExactlyTheCurrentLandingFamilies() {
        assertTrue(DasherRules.isForbiddenLanding(Material.GLASS));
        assertTrue(DasherRules.isForbiddenLanding(Material.RED_STAINED_GLASS));
        assertTrue(DasherRules.isForbiddenLanding(Material.BRICKS));
        assertTrue(DasherRules.isForbiddenLanding(Material.BRICK_STAIRS));
        assertTrue(DasherRules.isForbiddenLanding(Material.BRICK_SLAB));
        assertTrue(DasherRules.isForbiddenLanding(Material.IRON_BARS));
        assertTrue(DasherRules.isForbiddenLanding(Material.OAK_FENCE));
        assertTrue(DasherRules.isForbiddenLanding(Material.NETHER_BRICK_FENCE));

        assertFalse(DasherRules.isForbiddenLanding(Material.GLASS_PANE));
        assertFalse(DasherRules.isForbiddenLanding(Material.STONE_BRICKS));
        assertFalse(DasherRules.isForbiddenLanding(Material.OAK_FENCE_GATE));
        assertFalse(DasherRules.isForbiddenLanding(Material.STONE));
    }
}
