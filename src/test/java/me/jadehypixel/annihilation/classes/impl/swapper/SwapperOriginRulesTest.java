package me.jadehypixel.annihilation.classes.impl.swapper;

import org.bukkit.Material;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SwapperOriginRulesTest {
    @Test
    void onlyOneExactCollisionCubeCountsAsFullGround() {
        assertTrue(SwapperOriginRules.isFullCube(List.of(
                new BoundingBox(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D))));
        assertFalse(SwapperOriginRules.isFullCube(List.of(
                new BoundingBox(0.0D, 0.0D, 0.0D, 1.0D, 0.5D, 1.0D))));
        assertFalse(SwapperOriginRules.isFullCube(List.of(
                new BoundingBox(0.0D, 0.0D, 0.0D, 0.5D, 1.0D, 1.0D),
                new BoundingBox(0.5D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D))));
    }

    @Test
    void rejectsTheOfficialHazardExamplesAndDamagingPlants() {
        assertTrue(SwapperOriginRules.isDisallowedFeet(Material.WATER));
        assertTrue(SwapperOriginRules.isDisallowedFeet(Material.LAVA));
        assertTrue(SwapperOriginRules.isDisallowedFeet(Material.COBWEB));
        assertTrue(SwapperOriginRules.isDisallowedFeet(Material.POWDER_SNOW));
        assertTrue(SwapperOriginRules.isDisallowedFeet(Material.WITHER_ROSE));
        assertFalse(SwapperOriginRules.isDisallowedFeet(Material.SHORT_GRASS));
        assertFalse(SwapperOriginRules.isDisallowedFeet(Material.TORCH));
    }

    @Test
    void headAllowsOnlyAirVariantsOrWater() {
        assertTrue(SwapperOriginRules.isAllowedHead(Material.AIR));
        assertTrue(SwapperOriginRules.isAllowedHead(Material.CAVE_AIR));
        assertTrue(SwapperOriginRules.isAllowedHead(Material.WATER));
        assertFalse(SwapperOriginRules.isAllowedHead(Material.LAVA));
        assertFalse(SwapperOriginRules.isAllowedHead(Material.SHORT_GRASS));
    }
}
