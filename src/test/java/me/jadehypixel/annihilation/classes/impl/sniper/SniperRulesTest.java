package me.jadehypixel.annihilation.classes.impl.sniper;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SniperRulesTest {
    private final SniperSettings settings = SniperSettings.from(
            new ClassConfig(OfficialClassIds.SNIPER, ignored -> null));

    @Test
    void requiresTheConfiguredFullDrawBoundary() {
        assertFalse(SniperRules.isFullyDrawn(0.999F, settings.fullDrawForce()));
        assertTrue(SniperRules.isFullyDrawn(1.0F, settings.fullDrawForce()));
    }

    @Test
    void unbreakingReducesBothCostsOnlyToTheirPublishedMinima() {
        assertEquals(5, SniperRules.durabilityCost(false, 0, settings));
        assertEquals(3, SniperRules.durabilityCost(false, 2, settings));
        assertEquals(2, SniperRules.durabilityCost(false, 20, settings));
        assertEquals(10, SniperRules.durabilityCost(true, 0, settings));
        assertEquals(7, SniperRules.durabilityCost(true, 3, settings));
        assertEquals(7, SniperRules.durabilityCost(true, 20, settings));
    }

    @Test
    void compensatesBaseDamageAndClampsUpwardRecoil() {
        assertEquals(0.8D, SniperRules.adjustedBaseDamage(2.0D, settings), 0.000_001D);
        assertEquals(8.0F, SniperRules.recoilPitch(10.0F, 2.0D), 0.000_001F);
        assertEquals(-90.0F, SniperRules.recoilPitch(-89.0F, 2.0D), 0.000_001F);
    }
}
