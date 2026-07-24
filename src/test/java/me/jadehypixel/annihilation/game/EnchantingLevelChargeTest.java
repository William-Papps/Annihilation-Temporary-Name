package me.jadehypixel.annihilation.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnchantingLevelChargeTest {
    @Test
    void usesTheFullDisplayedRequirement() {
        assertEquals(30, EnchantingLevelCharge.fullCost(30, 3));
        assertEquals(17, EnchantingLevelCharge.fullCost(17, 2));
    }

    @Test
    void levelThirtyEnchantConsumesAllThirtyLevels() {
        assertEquals(0, EnchantingLevelCharge.remainingLevels(30, 30));
    }

    @Test
    void chargesFromTheLevelBeforeVanillaProcessesTheEnchant() {
        assertEquals(10, EnchantingLevelCharge.remainingLevels(40, 30));
        assertEquals(23, EnchantingLevelCharge.remainingLevels(40, 17));
    }

    @Test
    void rejectsInvalidNegativeInput() {
        assertThrows(IllegalArgumentException.class,
                () -> EnchantingLevelCharge.fullCost(-1, 1));
        assertThrows(IllegalArgumentException.class,
                () -> EnchantingLevelCharge.remainingLevels(10, -1));
    }
}
