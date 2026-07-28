package me.jadehypixel.annihilation.map.setup;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapSetupRulesTest {
    @Test
    void requiresSolidFloorAndTwoClearBodyBlocks() {
        assertTrue(MapSetupRules.hasSafeStandingSpace(true, true, true));
        assertFalse(MapSetupRules.hasSafeStandingSpace(true, true, false));
        assertFalse(MapSetupRules.hasSafeStandingSpace(true, false, true));
        assertFalse(MapSetupRules.hasSafeStandingSpace(false, true, true));
    }
}
