package me.jadehypixel.annihilation.classes.impl.hunter;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HunterRulesTest {
    @Test
    void radiusOneProducesTheOfficialMaximumThreeByThreeFootprint() {
        var offsets = HunterRules.footprintOffsets(1);

        assertEquals(9, offsets.size());
        assertEquals(9, Set.copyOf(offsets).size());
        assertTrue(offsets.contains(new HunterRules.Offset(0, 0)));
        assertTrue(offsets.contains(new HunterRules.Offset(-1, -1)));
        assertTrue(offsets.contains(new HunterRules.Offset(1, 1)));
    }

    @Test
    void radiusBoundaryIsInclusiveAndCornersOutsideSphereAreRejected() {
        assertTrue(HunterRules.withinRadius(100.0D, 10.0D));
        assertFalse(HunterRules.withinRadius(100.000_001D, 10.0D));
    }

    @Test
    void knockbackNormalizesHorizontalDirectionAndUsesExactVerticalForce() {
        Vector knockback = HunterRules.knockback(new Vector(3.0D, 9.0D, 4.0D), 2.0D, 0.5D);

        assertEquals(1.2D, knockback.getX(), 0.000_001D);
        assertEquals(1.6D, knockback.getZ(), 0.000_001D);
        assertEquals(0.5D, knockback.getY(), 0.000_001D);
    }
}
