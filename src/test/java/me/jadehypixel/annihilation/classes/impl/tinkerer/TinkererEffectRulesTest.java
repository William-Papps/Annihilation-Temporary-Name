package me.jadehypixel.annihilation.classes.impl.tinkerer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TinkererEffectRulesTest {
    @Test
    void absentEffectIsNewAndEarnsExperience() {
        TinkererEffectRules.Decision decision = TinkererEffectRules.decide(
                0, 900, null, null);

        assertTrue(decision.apply());
        assertTrue(decision.newlyGranted());
    }

    @Test
    void sameEffectRefreshesWithoutBeingNew() {
        TinkererEffectRules.Decision decision = TinkererEffectRules.decide(
                0, 900, 0, 120);

        assertTrue(decision.apply());
        assertFalse(decision.newlyGranted());
    }

    @Test
    void strongerPadOverwritesWeakerEffect() {
        TinkererEffectRules.Decision decision = TinkererEffectRules.decide(
                1, 400, 0, 800);

        assertTrue(decision.apply());
        assertFalse(decision.newlyGranted());
    }

    @Test
    void weakerPadNeverOverwritesStrongerEffect() {
        TinkererEffectRules.Decision decision = TinkererEffectRules.decide(
                0, 900, 1, 20);

        assertFalse(decision.apply());
        assertFalse(decision.newlyGranted());
    }

    @Test
    void fullyRefreshedEffectIsNotShortened() {
        TinkererEffectRules.Decision decision = TinkererEffectRules.decide(
                0, 900, 0, 1_000);

        assertFalse(decision.apply());
    }
}
