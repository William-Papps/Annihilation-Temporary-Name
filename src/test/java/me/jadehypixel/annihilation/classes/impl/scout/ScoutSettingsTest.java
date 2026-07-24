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
        assertEquals(0.26D, settings.physics().horizontalMultiplier());
        assertEquals(0.04D, settings.physics().verticalDifferenceMultiplier());
        assertEquals(0.06D, settings.physics().upwardDifferenceBonusMultiplier());
        assertEquals(0.0167D, settings.physics().distanceVerticalMultiplier());
        assertEquals(0.15D, settings.physics().verticalBoost());
        assertEquals(0.5D, settings.physics().momentumMultiplier());
        assertEquals(2.5D, settings.physics().maximumSpeed());
    }

    @Test
    void rejectsFallDamageAmplification() {
        ClassConfig config = new ClassConfig(
                OfficialClassIds.SCOUT,
                Map.of("classes.scout.grapple.fall-damage-multiplier", 1.1D)::get);

        assertThrows(IllegalArgumentException.class, () -> ScoutSettings.from(config));
    }

    @Test
    void rejectsNonPositiveMaximumGrappleSpeed() {
        ClassConfig config = new ClassConfig(
                OfficialClassIds.SCOUT,
                Map.of("classes.scout.grapple.physics.maximum-speed", 0.0D)::get);

        assertThrows(IllegalArgumentException.class, () -> ScoutSettings.from(config));
    }
}
