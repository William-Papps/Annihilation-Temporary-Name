package me.jadehypixel.annihilation.classes.impl.defender;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DefenderSettingsTest {
    @Test
    void defaultsSeparateOfficialValuesFromPresentationCadence() {
        DefenderSettings settings = DefenderSettings.from(new ClassConfig(
                OfficialClassIds.DEFENDER, ignored -> null));

        assertEquals(50.0D, settings.nexusRadius());
        assertEquals(0.10D, settings.missingHealthRatio());
        assertEquals(Duration.ofSeconds(20), settings.warpCooldown());
        assertEquals(10, settings.passivePeriodTicks());
        assertEquals(30, settings.regenerationDurationTicks());
        assertEquals(16.0D, settings.alertSoundRadius());
        assertEquals(16, settings.alertParticleCount());
        assertEquals(Duration.ofSeconds(3),
                settings.alertPlacementCooldown());
    }

    @Test
    void validatesConfigurationAndCrossFieldBounds() {
        assertThrows(IllegalArgumentException.class, () -> DefenderSettings.from(
                new ClassConfig(OfficialClassIds.DEFENDER,
                        path -> path.endsWith("passive.nexus-radius") ? 0 : null)));
        assertThrows(IllegalArgumentException.class, () -> DefenderSettings.from(
                new ClassConfig(OfficialClassIds.DEFENDER,
                        path -> path.endsWith("warp.cooldown-seconds") ? 0 : null)));
        assertThrows(IllegalArgumentException.class, () -> DefenderSettings.from(
                new ClassConfig(OfficialClassIds.DEFENDER, path -> {
                    if (path.endsWith("passive.period-ticks")) {
                        return 10;
                    }
                    return path.endsWith("passive.regeneration-duration-ticks") ? 10 : null;
                })));
    }
}
