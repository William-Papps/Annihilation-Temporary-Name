package me.jadehypixel.annihilation.classes.impl.enchanter;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnchanterSettingsTest {
    @Test
    void defaultsSeparateOfficialValuesFromDocumentedApproximations() {
        EnchanterSettings settings = EnchanterSettings.from(new ClassConfig(
                OfficialClassIds.ENCHANTER, ignored -> null));

        assertEquals(2.0D, settings.selfExperienceMultiplier());
        assertEquals(1.25D, settings.allyExperienceMultiplier());
        assertEquals(10.0D, settings.intensifierRadius());
        assertEquals(Duration.ofSeconds(30), settings.intensifierDuration());
        assertEquals(Duration.ofSeconds(120), settings.intensifierCooldown());
        assertEquals(0.30D, settings.enchantUpgradeChance());
        assertEquals(7.0D, settings.shieldHealthThreshold());
        assertEquals(1.0D, settings.shieldHealthPerLevel());
        assertEquals(30, settings.maximumShieldLevelsPerDamage());
        assertEquals(10, settings.particlePeriodTicks());
        assertEquals(8, settings.particleCount());
    }

    @Test
    void validatesConfigurationBounds() {
        assertThrows(IllegalArgumentException.class, () -> EnchanterSettings.from(
                configured("intensifier.radius-blocks", 0)));
        assertThrows(IllegalArgumentException.class, () -> EnchanterSettings.from(
                configured("intensifier.duration-seconds", 0)));
        assertThrows(IllegalArgumentException.class, () -> EnchanterSettings.from(
                configured("enchant.upgrade-chance", 1.1D)));
        assertThrows(IllegalArgumentException.class, () -> EnchanterSettings.from(
                configured("shield.health-per-level", 0)));
        assertThrows(IllegalArgumentException.class, () -> EnchanterSettings.from(
                configured("shield.maximum-levels-per-damage", 0)));
    }

    private static ClassConfig configured(String suffix, Object value) {
        return new ClassConfig(
                OfficialClassIds.ENCHANTER,
                path -> path.endsWith(suffix) ? value : null);
    }
}
