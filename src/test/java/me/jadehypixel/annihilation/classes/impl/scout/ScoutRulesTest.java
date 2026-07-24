package me.jadehypixel.annihilation.classes.impl.scout;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoutRulesTest {
    @Test
    void recognizesEveryOfficialGrappleRestriction() {
        assertEquals(ScoutRules.GrappleBlockReason.ON_FIRE,
                reason(true, false, false, false, false));
        assertEquals(ScoutRules.GrappleBlockReason.SLOWED,
                reason(false, true, false, false, false));
        assertEquals(ScoutRules.GrappleBlockReason.IMMOBILIZED,
                reason(false, false, true, false, false));
        assertEquals(ScoutRules.GrappleBlockReason.DEEP_WATER,
                reason(false, false, false, true, false));
        assertEquals(ScoutRules.GrappleBlockReason.COMBAT_TAGGED,
                reason(false, false, false, false, true));
        assertTrue(ScoutRules.grappleBlockReason(
                false, false, false, false, false).isEmpty());
    }

    private static ScoutRules.GrappleBlockReason reason(
            boolean fire,
            boolean slow,
            boolean immobilized,
            boolean water,
            boolean tagged
    ) {
        return ScoutRules.grappleBlockReason(
                fire, slow, immobilized, water, tagged).orElseThrow();
    }
}
