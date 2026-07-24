package me.jadehypixel.annihilation.classes.impl.bard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BardWeaknessCompensationTest {
    @Test
    void offsetsModernVanillaWeaknessToPublishedShotbowPenalty() {
        assertEquals(10.5D,
                BardWeaknessCompensation.compensationAmount(-12.0D, 1.5D));
    }

    @Test
    void rejectsInvalidPenaltyInputs() {
        assertThrows(IllegalArgumentException.class, () ->
                BardWeaknessCompensation.compensationAmount(-12.0D, -1.0D));
        assertThrows(IllegalArgumentException.class, () ->
                BardWeaknessCompensation.compensationAmount(Double.NaN, 1.5D));
    }
}
