package me.jadehypixel.annihilation.classes.impl.archer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ArcherSettingsTest {
    @Test
    void officialCooldownsAreDefaultsAndGeometryIsConfigurable() {
        ArcherSettings defaults = ArcherSettings.from(new ClassConfig(
                OfficialClassIds.ARCHER, ignored -> null));
        ArcherSettings configured = ArcherSettings.from(new ClassConfig(
                OfficialClassIds.ARCHER,
                Map.of(
                        "classes.archer.rain.radius", 6.0D,
                        "classes.archer.rain.arrow-count", 24)::get));

        assertEquals(Duration.ofSeconds(30), defaults.rainCooldown());
        assertEquals(Duration.ofSeconds(50), defaults.poisonCooldown());
        assertEquals(Duration.ofSeconds(10), defaults.poisonEffectDuration());
        assertEquals(6.0D, configured.rainRadius());
        assertEquals(24, configured.rainArrowCount());
    }
}
