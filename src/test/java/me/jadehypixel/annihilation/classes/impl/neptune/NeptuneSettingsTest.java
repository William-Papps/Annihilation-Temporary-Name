package me.jadehypixel.annihilation.classes.impl.neptune;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NeptuneSettingsTest {
    @Test
    void defaultsSeparatePublishedValuesFromConfigurableFallbacks() {
        NeptuneSettings settings = NeptuneSettings.from(
                new ClassConfig(OfficialClassIds.NEPTUNE, ignored -> null));

        assertEquals(Duration.ofSeconds(3), settings.frozenBlockLifetime());
        assertEquals(8, settings.cardinalForwardReach());
        assertEquals(6, settings.diagonalForwardReach());
        assertEquals(2, settings.backwardReach());
        assertEquals(2, settings.halfWidth());
        assertEquals(Duration.ofSeconds(20), settings.tidebringerCooldown());
        assertEquals(3, settings.riptideLevel());
        assertEquals(1, settings.loyaltyLevel());
        assertEquals(Duration.ofSeconds(8), settings.curseDuration());
        assertEquals(8, settings.cursePulseCount());
        assertEquals(6.0D, settings.curseTotalDamage());
        assertEquals(0.75D, settings.curseDamagePerPulse());
    }

    @Test
    void acceptsValidatedOverrides() {
        NeptuneSettings settings = NeptuneSettings.from(new ClassConfig(
                OfficialClassIds.NEPTUNE,
                path -> path.endsWith("curse.pulse-count") ? 3 : null));

        assertEquals(3, settings.cursePulseCount());
        assertEquals(2.0D, settings.curseDamagePerPulse());
    }
}
