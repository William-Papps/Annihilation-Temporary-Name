package me.jadehypixel.annihilation.classes.unlock;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlockRequirementTest {
    @Test
    void defaultAccessIsAlwaysSatisfied() {
        assertTrue(new DefaultUnlock().isSatisfied(0, false));
    }

    @Test
    void rankUnlockUsesInclusiveThresholdAndIgnoresPurchases() {
        RankUnlock requirement = new RankUnlock(2_000);

        assertFalse(requirement.isSatisfied(1_999, true));
        assertTrue(requirement.isSatisfied(2_000, false));
    }

    @Test
    void purchaseUnlockRepresentsPriorOwnershipRatherThanBalance() {
        XpPurchase requirement = new XpPurchase(15_000);

        assertFalse(requirement.isSatisfied(100_000, false));
        assertTrue(requirement.isSatisfied(0, true));
    }

    @Test
    void dualUnlockAcceptsEitherOfficialPath() {
        RankOrPurchase requirement = new RankOrPurchase(50_000, 15_000);

        assertFalse(requirement.isSatisfied(49_999, false));
        assertTrue(requirement.isSatisfied(50_000, false));
        assertTrue(requirement.isSatisfied(0, true));
    }

    @Test
    void invalidEconomyValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new RankUnlock(0));
        assertThrows(IllegalArgumentException.class, () -> new XpPurchase(-1));
        assertThrows(IllegalArgumentException.class, () -> new RankOrPurchase(1, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new DefaultUnlock().isSatisfied(-1, false));
    }
}
