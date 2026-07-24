package me.jadehypixel.annihilation;

import org.bukkit.Material;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnnihilationPluginResourceRulesTest {
    @BeforeEach
    void setUp() {
        MockBukkit.mock().addSimpleWorld("world");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void everyLogFamilyRewardsTheMatchingOakShape() {
        assertEquals(Material.OAK_LOG,
                AnnihilationPlugin.oakLogVariant(Material.SPRUCE_LOG));
        assertEquals(Material.OAK_WOOD,
                AnnihilationPlugin.oakLogVariant(Material.CRIMSON_HYPHAE));
        assertEquals(Material.STRIPPED_OAK_LOG,
                AnnihilationPlugin.oakLogVariant(Material.STRIPPED_CHERRY_LOG));
        assertEquals(Material.STRIPPED_OAK_WOOD,
                AnnihilationPlugin.oakLogVariant(Material.STRIPPED_WARPED_HYPHAE));
    }

    @Test
    void swordsAndHoesBreakLeavesButAxesDoNot() {
        assertTrue(AnnihilationPlugin.hasDesiredTool(
                Material.OAK_LEAVES, Material.STONE_SWORD, false));
        assertTrue(AnnihilationPlugin.hasDesiredTool(
                Material.OAK_LEAVES, Material.WOODEN_HOE, false));
        assertFalse(AnnihilationPlugin.hasDesiredTool(
                Material.OAK_LEAVES, Material.DIAMOND_AXE, false));
    }
}
