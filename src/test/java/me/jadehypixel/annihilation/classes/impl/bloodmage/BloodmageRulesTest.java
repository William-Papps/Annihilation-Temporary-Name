package me.jadehypixel.annihilation.classes.impl.bloodmage;

import org.bukkit.Material;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BloodmageRulesTest {
    @Test
    void corruptUsesAnExactSphere() {
        assertTrue(BloodmageRules.isInsideSphere(3, 4, 0, 0, 0, 0, 5));
        assertFalse(BloodmageRules.isInsideSphere(3.01, 4, 0, 0, 0, 0, 5));
    }

    @Test
    void terraformFootprintIsAnInclusiveFiveBlockDisk() {
        var offsets = BloodmageRules.terraformOffsets(5);

        assertEquals(81, offsets.size());
        assertTrue(offsets.contains(new BloodmageRules.HorizontalOffset(5, 0)));
        assertFalse(offsets.contains(new BloodmageRules.HorizontalOffset(5, 1)));
    }

    @Test
    void terrainPaletteKeepsOrganicNetherPresentationSeparateFromDepth() {
        assertEquals(Material.CRIMSON_NYLIUM,
                BloodmageRules.replacement(Material.GRASS_BLOCK, true));
        assertEquals(Material.NETHERRACK,
                BloodmageRules.replacement(Material.DIRT, false));
        assertEquals(Material.CRIMSON_HYPHAE,
                BloodmageRules.replacement(Material.OAK_LOG, true));
        assertEquals(Material.NETHER_WART_BLOCK,
                BloodmageRules.replacement(Material.OAK_LEAVES, true));
    }

    @Test
    void poisonRecognizesOnlyDirectMeleeCauses() {
        assertTrue(BloodmageRules.isDirectMelee(
                EntityDamageEvent.DamageCause.ENTITY_ATTACK));
        assertTrue(BloodmageRules.isDirectMelee(
                EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK));
        assertFalse(BloodmageRules.isDirectMelee(
                EntityDamageEvent.DamageCause.PROJECTILE));
    }
}
