package me.jadehypixel.annihilation.classes.impl.succubus;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SuccubusRulesTest {
    @Test
    void executesAtExactlyThirtyPercentAcrossMaximumHealthValues() {
        assertTrue(SuccubusRules.canExecute(6.0D, 20.0D, 0.30D));
        assertFalse(SuccubusRules.canExecute(6.01D, 20.0D, 0.30D));
        assertTrue(SuccubusRules.canExecute(12.0D, 40.0D, 0.30D));
        assertFalse(SuccubusRules.canExecute(12.01D, 40.0D, 0.30D));
    }

    @Test
    void transferCapsAtTheCurrentMaximumHealth() {
        assertEquals(16.0D, SuccubusRules.transferredHealth(10.0D, 20.0D, 6.0D));
        assertEquals(20.0D, SuccubusRules.transferredHealth(18.0D, 20.0D, 6.0D));
    }

    @Test
    void rejectsInvalidHealthInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> SuccubusRules.canExecute(21.0D, 20.0D, 0.30D));
        assertThrows(IllegalArgumentException.class,
                () -> SuccubusRules.transferredHealth(10.0D, 20.0D, -1.0D));
    }
}
