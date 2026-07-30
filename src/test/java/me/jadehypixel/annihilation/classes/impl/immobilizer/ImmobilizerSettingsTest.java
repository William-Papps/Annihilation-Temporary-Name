package me.jadehypixel.annihilation.classes.impl.immobilizer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImmobilizerSettingsTest {
    @Test
    void canonicalDefaultsMatchCurrentWikiAndSelectedTargetingModel() {
        ImmobilizerSettings settings = ImmobilizerSettings.from(
                new ClassConfig(OfficialClassIds.IMMOBILIZER, ignored -> null));

        assertEquals(5.0D, settings.targetRange());
        assertEquals(120.0D, settings.targetConeDegrees());
        assertEquals(20.0D, settings.maximumArmorPoints());
        assertEquals(Duration.ofSeconds(3), settings.minimumHoldDuration());
        assertEquals(Duration.ofSeconds(6), settings.maximumHoldDuration());
        assertEquals(Duration.ofSeconds(15), settings.victimImmunity());
        assertEquals(5.0D, settings.areaRadius());
        assertEquals(Duration.ofSeconds(6), settings.areaSlownessDuration());
        assertEquals(Duration.ofSeconds(30), settings.abilityCooldown());
        assertEquals(10L, settings.immunityParticlePeriodTicks());
    }

    @Test
    void rejectsMaximumHoldShorterThanMinimum() {
        ClassConfig invalid = new ClassConfig(
                OfficialClassIds.IMMOBILIZER,
                path -> path.endsWith("maximum-seconds") ? 1 : null);

        assertThrows(IllegalArgumentException.class, () -> ImmobilizerSettings.from(invalid));
    }
}
