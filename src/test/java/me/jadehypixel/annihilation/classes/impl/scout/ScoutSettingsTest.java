package me.jadehypixel.annihilation.classes.impl.scout;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ScoutSettingsTest {
    @Test
    void loadsWikiAndOfficialChangelogValues() {
        ScoutSettings settings = ScoutSettings.from(new ClassConfig(
                OfficialClassIds.SCOUT, ignored -> null));

        assertEquals(1, settings.passiveSpeedLevel());
        assertEquals(Duration.ofMillis(200), settings.grappleCooldown());
        assertEquals(Duration.ofSeconds(5), settings.combatTagDuration());
        assertEquals(0.5D, settings.fallDamageMultiplier());
        assertEquals(0.25D, settings.durabilityLossChance());
    }

    @Test
    void rejectsFallDamageAmplification() {
        ClassConfig config = new ClassConfig(
                OfficialClassIds.SCOUT,
                Map.of("classes.scout.grapple.fall-damage-multiplier", 1.1D)::get);

        assertThrows(IllegalArgumentException.class, () -> ScoutSettings.from(config));
    }
}
