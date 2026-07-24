package me.jadehypixel.annihilation.classes.impl.scorpio;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScorpioLandingRulesTest {
    @Test
    void acceptsExactlyThreeNonSolidBlocks() {
        assertTrue(ScorpioLandingRules.hasThreeNonSolidBlocks(
                List.of(false, false, false)));
    }

    @Test
    void rejectsAnySolidBlockOrAnIncompleteColumn() {
        assertFalse(ScorpioLandingRules.hasThreeNonSolidBlocks(
                List.of(false, true, false)));
        assertFalse(ScorpioLandingRules.hasThreeNonSolidBlocks(
                List.of(false, false)));
    }
}
