package me.jadehypixel.annihilation.classes.random;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChanceRollerTest {
    @Test
    void deterministicSourceExercisesProbabilityBoundary() {
        ChanceRoller roller = new ChanceRoller(new FixedRandom(0.669D, 0));

        assertTrue(roller.roll(0.67D));
        assertFalse(new ChanceRoller(new FixedRandom(0.67D, 0)).roll(0.67D));
        assertFalse(roller.roll(0.0D));
        assertTrue(roller.roll(1.0D));
    }

    @Test
    void inclusiveIntegerRangeUsesInjectedValue() {
        ChanceRoller roller = new ChanceRoller(new FixedRandom(0.0D, 2));

        assertEquals(7, roller.betweenInclusive(5, 8));
        assertEquals(5, roller.betweenInclusive(5, 5));
    }

    @Test
    void rejectsInvalidRanges() {
        ChanceRoller roller = new ChanceRoller(new FixedRandom(0.0D, 0));

        assertThrows(IllegalArgumentException.class, () -> roller.roll(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> roller.roll(-0.1D));
        assertThrows(IllegalArgumentException.class, () -> roller.betweenInclusive(8, 5));
    }

    private record FixedRandom(double nextDouble, int nextInt) implements ClassRandom {
        @Override
        public int nextInt(int bound) {
            if (nextInt < 0 || nextInt >= bound) {
                throw new AssertionError("Fixed value outside requested bound");
            }
            return nextInt;
        }
    }
}
