package me.jadehypixel.annihilation.classes.impl.berserker;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BerserkerSettingsTest {
    @Test
    void canonicalDefaultsMatchCurrentOfficialSources() {
        BerserkerSettings settings = BerserkerSettings.from(
                new ClassConfig(OfficialClassIds.BERSERKER, ignored -> null));

        assertEquals(20, settings.baselineHealth());
        assertEquals(30, settings.fullHeartThresholdHealth());
        assertEquals(40, settings.maximumHealth());
        assertEquals(2, settings.fullHeartKillGain());
        assertEquals(1, settings.halfHeartKillGain());
        assertEquals(10, settings.deathLoss());
        assertEquals(20.0D, settings.maximumArmorPoints());
        assertEquals(200.0D, settings.armorDifferenceDivisor());
        assertEquals(Duration.ofSeconds(20), settings.willDuration());
        assertEquals(Duration.ofSeconds(65), settings.willCooldown());
        assertEquals(Duration.ofSeconds(30), settings.freshSpawnProtection());
    }

    @Test
    void rejectsInvalidHealthOrderingAndCooldown() {
        ClassConfig invalidHealth = new ClassConfig(
                OfficialClassIds.BERSERKER,
                path -> path.endsWith("health.baseline") ? 31 : null);
        assertThrows(IllegalArgumentException.class, () -> BerserkerSettings.from(invalidHealth));

        ClassConfig invalidCooldown = new ClassConfig(
                OfficialClassIds.BERSERKER,
                path -> path.endsWith("cooldown-seconds") ? 19 : null);
        assertThrows(IllegalArgumentException.class, () -> BerserkerSettings.from(invalidCooldown));
    }
}
