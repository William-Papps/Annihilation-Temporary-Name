package me.jadehypixel.annihilation.classes.impl.spider;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpiderLandingGraceRulesTest {
    @Test
    void absorptionIsIncludedWhenDeterminingWhetherTheFallIsFatal() {
        assertFalse(SpiderLandingGraceRules.isFatal(20.0D, 4.0D, 23.99D));
        assertTrue(SpiderLandingGraceRules.isFatal(20.0D, 4.0D, 24.0D));
    }

    @Test
    void survivingHealthIsOneHeartUnlessMaximumHealthIsLower() {
        assertEquals(2.0D, SpiderLandingGraceRules.survivingHealth(2.0D, 20.0D));
        assertEquals(1.0D, SpiderLandingGraceRules.survivingHealth(2.0D, 1.0D));
    }
}
