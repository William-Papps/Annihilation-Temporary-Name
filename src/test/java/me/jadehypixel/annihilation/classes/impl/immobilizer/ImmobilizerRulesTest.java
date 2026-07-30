package me.jadehypixel.annihilation.classes.impl.immobilizer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImmobilizerRulesTest {
    private final ImmobilizerSettings settings = ImmobilizerSettings.from(
            new ClassConfig(OfficialClassIds.IMMOBILIZER, ignored -> null));

    @Test
    void linearlyScalesFromThreeToSixSecondsAcrossTwentyArmorPoints() {
        assertEquals(60, ImmobilizerRules.holdTicks(0.0D, settings));
        assertEquals(75, ImmobilizerRules.holdTicks(5.0D, settings));
        assertEquals(90, ImmobilizerRules.holdTicks(10.0D, settings));
        assertEquals(120, ImmobilizerRules.holdTicks(20.0D, settings));
    }

    @Test
    void clampsOutOfRangeArmorAndRejectsNonFiniteValues() {
        assertEquals(60, ImmobilizerRules.holdTicks(-5.0D, settings));
        assertEquals(120, ImmobilizerRules.holdTicks(40.0D, settings));
        assertThrows(IllegalArgumentException.class,
                () -> ImmobilizerRules.holdTicks(Double.NaN, settings));
    }
}
