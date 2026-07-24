package me.jadehypixel.annihilation.classes.impl.scorpio;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScorpioRulesTest {
    @Test
    void weaknessAppliesOnTheFourthConsecutiveEnemyHookAndResetsProgress() {
        ScorpioRules.EnemyHookProgress first = ScorpioRules.successfulEnemyHook(0, 3);
        ScorpioRules.EnemyHookProgress second = ScorpioRules.successfulEnemyHook(1, 3);
        ScorpioRules.EnemyHookProgress third = ScorpioRules.successfulEnemyHook(2, 3);
        ScorpioRules.EnemyHookProgress fourth = ScorpioRules.successfulEnemyHook(3, 3);

        assertEquals(1, first.completedSuccesses());
        assertEquals(2, second.completedSuccesses());
        assertEquals(3, third.completedSuccesses());
        assertFalse(first.appliesWeakness());
        assertFalse(second.appliesWeakness());
        assertFalse(third.appliesWeakness());
        assertTrue(fourth.appliesWeakness());
        assertEquals(0, fourth.completedSuccesses());
    }

    @Test
    void allyLaunchIsHorizontalAndUsesConfiguredSpeed() {
        Vector result = ScorpioRules.horizontalLaunch(
                new Vector(0.0D, 64.0D, 0.0D),
                new Vector(3.0D, 100.0D, 4.0D),
                1.5D);

        assertEquals(0.9D, result.getX(), 1.0E-9D);
        assertEquals(0.0D, result.getY(), 1.0E-9D);
        assertEquals(1.2D, result.getZ(), 1.0E-9D);
    }

    @Test
    void zeroDistanceProducesNoLaunchAndInvalidValuesAreRejected() {
        assertEquals(new Vector(), ScorpioRules.horizontalLaunch(
                new Vector(2.0D, 64.0D, 2.0D),
                new Vector(2.0D, 80.0D, 2.0D),
                1.5D));
        assertThrows(IllegalArgumentException.class,
                () -> ScorpioRules.successfulEnemyHook(-1, 3));
        assertThrows(IllegalArgumentException.class,
                () -> ScorpioRules.horizontalLaunch(new Vector(), new Vector(1, 0, 0), -1.0D));
    }
}
