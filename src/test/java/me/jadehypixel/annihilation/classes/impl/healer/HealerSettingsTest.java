package me.jadehypixel.annihilation.classes.impl.healer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HealerSettingsTest {
    @Test
    void loadsCurrentWikiAndOfficialChangelogDefaults() {
        HealerSettings settings = HealerSettings.from(new ClassConfig(
                OfficialClassIds.HEALER, ignored -> null));

        assertEquals(6.0D, settings.areaRadius());
        assertEquals(3, settings.areaMaxTargets());
        assertEquals(Duration.ofSeconds(3), settings.areaRegenerationDuration());
        assertEquals(Duration.ofMillis(1_500), settings.areaHealerRegenerationDuration());
        assertEquals(Duration.ofSeconds(15), settings.areaCooldown());
        assertEquals(Duration.ofSeconds(5), settings.areaWeaknessDuration());
        assertEquals(10, settings.directRangeBlocks());
        assertEquals(15.0D, settings.directHealAmount());
        assertEquals(Duration.ofSeconds(45), settings.directCooldown());
        assertEquals(Duration.ofSeconds(15), settings.directWeaknessDuration());
        assertEquals(2, settings.experiencePerPlayer());
        assertEquals(10.0D, settings.healthDisplayRadius());
    }

    @Test
    void rejectsAnAreaWithNoTargets() {
        ClassConfig config = new ClassConfig(
                OfficialClassIds.HEALER,
                Map.of("classes.healer.area.max-targets", 0)::get);

        assertThrows(IllegalArgumentException.class, () -> HealerSettings.from(config));
    }
}
