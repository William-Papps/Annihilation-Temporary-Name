package me.jadehypixel.annihilation.classes.impl.engineer;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EngineerRulesTest {
    @Test
    void radiusBoundaryIsInclusive() {
        assertTrue(EngineerRules.withinRadius(100.0D, 10.0D));
        assertFalse(EngineerRules.withinRadius(100.000_001D, 10.0D));
    }

    @Test
    void officialNineteenTickFuseIsPreservedExactly() {
        assertEquals(19, EngineerRules.durationTicks(Duration.ofMillis(950)));
        assertEquals(120, EngineerRules.durationTicks(Duration.ofSeconds(6)));
        assertEquals(200, EngineerRules.durationTicks(Duration.ofSeconds(10)));
    }

    @Test
    void evertoolUsesShearsBeforeVanillaStoneToolTagsAndNeverChoosesSword() {
        assertEquals(Material.SHEARS, EngineerRules.evertoolFor(Material.WHITE_WOOL));
        assertEquals(Material.SHEARS, EngineerRules.evertoolFor(Material.OAK_LEAVES));
        assertEquals(Material.STONE_PICKAXE, EngineerRules.evertoolFor(Material.STONE));
        assertEquals(Material.STONE_AXE, EngineerRules.evertoolFor(Material.OAK_LOG));
        assertEquals(Material.STONE_SHOVEL, EngineerRules.evertoolFor(Material.DIRT));
        assertEquals(Material.STONE_HOE, EngineerRules.evertoolFor(Material.SCULK));
        assertEquals(Material.BLAZE_ROD, EngineerRules.evertoolFor(Material.GLASS));
    }
}
