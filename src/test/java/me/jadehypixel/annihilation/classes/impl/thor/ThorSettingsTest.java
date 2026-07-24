package me.jadehypixel.annihilation.classes.impl.thor;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ThorSettingsTest {
    @Test
    void canonicalDefaultsMatchCurrentWikiAndGentleIridium() {
        ThorSettings settings = ThorSettings.from(
                new ClassConfig(OfficialClassIds.THOR, ignored -> null));

        assertEquals(10.0D, settings.radius());
        assertEquals(5.0D, settings.magicDamage());
        assertEquals(Duration.ofSeconds(20), settings.resistanceDuration());
        assertEquals(Duration.ofSeconds(40), settings.cooldown());
    }

    @Test
    void rejectsAnOutOfRangeRadius() {
        ClassConfig config = new ClassConfig(
                OfficialClassIds.THOR,
                path -> path.endsWith("radius") ? 101.0D : null);

        assertThrows(IllegalArgumentException.class, () -> ThorSettings.from(config));
    }
}
