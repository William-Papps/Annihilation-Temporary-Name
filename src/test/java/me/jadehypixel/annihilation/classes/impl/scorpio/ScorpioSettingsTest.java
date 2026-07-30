package me.jadehypixel.annihilation.classes.impl.scorpio;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScorpioSettingsTest {
    @Test
    void defaultsMatchTheOfficiallyDocumentedValuesAndRecordedFallbacks() {
        ScorpioSettings settings = ScorpioSettings.from(
                new ClassConfig(OfficialClassIds.SCORPIO, ignored -> null));

        assertEquals(Duration.ofSeconds(3), settings.hookLifetime());
        assertEquals(Duration.ofSeconds(3), settings.hookCooldown());
        assertEquals(0.5D, settings.projectileSpeedMultiplier());
        assertEquals(Duration.ofMillis(300), settings.enemyTeleportDelay());
        assertEquals(0.5D, settings.enemyLandingDistance());
        assertEquals(Duration.ofSeconds(10), settings.enemyFallImmunity());
        assertEquals(1.5D, settings.allyLaunchSpeed());
        assertEquals(Duration.ofSeconds(5), settings.allyFallImmunity());
        assertEquals(3, settings.successfulHooksBeforeWeakness());
        assertEquals(1, settings.weaknessLevel());
        assertEquals(Duration.ofSeconds(2), settings.weaknessDuration());
    }

    @Test
    void acceptsValidatedConfigurationOverrides() {
        ScorpioSettings settings = ScorpioSettings.from(new ClassConfig(
                OfficialClassIds.SCORPIO,
                path -> path.endsWith("ally.horizontal-launch-speed") ? 2.25D : null));

        assertEquals(2.25D, settings.allyLaunchSpeed());
    }
}
