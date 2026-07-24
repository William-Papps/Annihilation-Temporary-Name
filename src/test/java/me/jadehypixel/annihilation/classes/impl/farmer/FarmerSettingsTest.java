package me.jadehypixel.annihilation.classes.impl.farmer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FarmerSettingsTest {
    @Test
    void defaultsMatchPublishedCurrentValuesAndIsolateTheTallGrassGap() {
        FarmerSettings settings = FarmerSettings.from(new ClassConfig(
                OfficialClassIds.FARMER, ignored -> null));

        assertEquals(13.0D, settings.abilityRadius());
        assertEquals(Duration.ofSeconds(30), settings.feastCooldown());
        assertEquals(4.0F, settings.feastSaturation());
        assertEquals(Duration.ofSeconds(90), settings.famineCooldown());
        assertEquals(Duration.ofSeconds(30), settings.famineDuration());
        assertEquals(5, settings.famineMinimumFood());
        assertEquals(0.30D, settings.foodBonusChance());
        assertEquals(2.0D, settings.foodHealing());
        assertEquals(2.0F, settings.foodSaturation());
        assertEquals(0.01D, settings.usefulDropChance());
        assertEquals(0.0025D, settings.appleDropChance());
        assertEquals(0.10D, settings.tallGrassDropChance());
        assertEquals(Duration.ofSeconds(80), settings.cropProtection());
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> FarmerSettings.from(
                configured("abilities.radius-blocks", 0)));
        assertThrows(IllegalArgumentException.class, () -> FarmerSettings.from(
                configured("famine.minimum-food-points", 21)));
        assertThrows(IllegalArgumentException.class, () -> FarmerSettings.from(
                configured("food.bonus-chance", 1.1D)));
        assertThrows(IllegalArgumentException.class, () -> FarmerSettings.from(
                configured("harvest.teammate-protection-seconds", 0)));
    }

    private static ClassConfig configured(String suffix, Object value) {
        return new ClassConfig(
                OfficialClassIds.FARMER,
                path -> path.endsWith(suffix) ? value : null);
    }
}
