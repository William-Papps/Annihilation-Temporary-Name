package me.jadehypixel.annihilation.classes.impl.robinhood;

import org.bukkit.potion.PotionEffectTypeCategory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RobinHoodRulesTest {
    @Test
    void retainedHealthKeepsDamageAndClampsToMaximum() {
        assertEquals(11.5D, RobinHoodRules.retainedHealth(11.5D, 30.0D));
        assertEquals(30.0D, RobinHoodRules.retainedHealth(40.0D, 30.0D));
    }

    @Test
    void retainedHealthRejectsDeadOrInvalidValues() {
        assertThrows(IllegalArgumentException.class,
                () -> RobinHoodRules.retainedHealth(0.0D, 30.0D));
        assertThrows(IllegalArgumentException.class,
                () -> RobinHoodRules.retainedHealth(Double.NaN, 30.0D));
    }

    @Test
    void onlyHarmfulPotionCategoryIsNegative() {
        assertTrue(RobinHoodRules.isNegativeEffect(PotionEffectTypeCategory.HARMFUL));
        assertFalse(RobinHoodRules.isNegativeEffect(PotionEffectTypeCategory.BENEFICIAL));
        assertFalse(RobinHoodRules.isNegativeEffect(PotionEffectTypeCategory.NEUTRAL));
    }
}
