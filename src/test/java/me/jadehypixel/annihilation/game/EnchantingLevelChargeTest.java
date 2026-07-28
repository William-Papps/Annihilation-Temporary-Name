package me.jadehypixel.annihilation.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnchantingLevelChargeTest {
    @Test
    void usesTheFullDisplayedRequirement() {
        assertEquals(30, EnchantingLevelCharge.fullCost(30));
        assertEquals(17, EnchantingLevelCharge.fullCost(17));
    }

    @Test
    void levelThirtyBottomOfferLeavesPaperExactlyThreeLevelsToConsume() {
        assertEquals(3,
                EnchantingLevelCharge.remainingBeforeVanillaCharge(30, 30, 2));
    }

    @Test
    void supplementalAndNativeChargesEqualTheDisplayedRequirement() {
        int levelThirtyBeforeNative =
                EnchantingLevelCharge.remainingBeforeVanillaCharge(40, 30, 2);
        int levelSeventeenBeforeNative =
                EnchantingLevelCharge.remainingBeforeVanillaCharge(40, 17, 1);

        assertEquals(10, levelThirtyBeforeNative - 3);
        assertEquals(23, levelSeventeenBeforeNative - 2);
    }

    @Test
    void rejectsInvalidNegativeInput() {
        assertThrows(IllegalArgumentException.class,
                () -> EnchantingLevelCharge.fullCost(-1));
        assertThrows(IllegalArgumentException.class,
                () -> EnchantingLevelCharge.remainingBeforeVanillaCharge(
                        10, -1, 0));
        assertThrows(IllegalArgumentException.class,
                () -> EnchantingLevelCharge.remainingBeforeVanillaCharge(
                        10, 5, 3));
    }
}
