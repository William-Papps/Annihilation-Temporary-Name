package me.jadehypixel.annihilation.classes.impl.vampire;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VampireSettingsTest {
    @Test
    void defaultsMatchTheCurrentOfficialValuesAndRecordedGeometryFallbacks() {
        VampireSettings settings = VampireSettings.from(
                new ClassConfig(OfficialClassIds.VAMPIRE, ignored -> null));

        assertEquals(0.15D, settings.daytimeDrainChance());
        assertEquals(0.30D, settings.nighttimeDrainChance());
        assertEquals(1.0D, settings.healthTransfer());
        assertEquals(10.0D, settings.bloodSenseHorizontalRange());
        assertEquals(8.0D, settings.bloodSenseVerticalRange());
        assertEquals(Duration.ofSeconds(3), settings.bloodSenseDuration());
        assertEquals(Duration.ofSeconds(3), settings.bloodSenseCooldown());
        assertEquals(30, settings.dispatchRangeBlocks());
        assertEquals(60.0D, settings.dispatchMaximumRearAngleDegrees());
        assertEquals(1.0D, settings.dispatchBehindDistance());
        assertEquals(Duration.ofSeconds(40), settings.dispatchCooldown());
        assertEquals(Duration.ofSeconds(8), settings.deathBatDuration());
    }

    @Test
    void acceptsValidatedConfigurationOverrides() {
        VampireSettings settings = VampireSettings.from(new ClassConfig(
                OfficialClassIds.VAMPIRE,
                path -> path.endsWith("dispatch.maximum-rear-angle-degrees") ? 45.0D : null));

        assertEquals(45.0D, settings.dispatchMaximumRearAngleDegrees());
    }
}
