package me.jadehypixel.annihilation.classes.impl.pyro;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PyroSettingsTest {
    @Test
    void canonicalDefaultsMatchCurrentWikiRevision() {
        PyroSettings settings = PyroSettings.from(
                new ClassConfig(OfficialClassIds.PYRO, ignored -> null));

        assertEquals(0.25D, settings.meleeIgniteChance());
        assertEquals(Duration.ofSeconds(3), settings.meleeBurnDuration());
        assertEquals(Duration.ofSeconds(20), settings.arrowBurnDuration());
        assertEquals(5.0D, settings.firestormRadius());
        assertEquals(Duration.ofSeconds(6), settings.firestormEnemyBurnDuration());
        assertEquals(4.0D, settings.firestormBurningBonusDamage());
        assertEquals(Duration.ofSeconds(10), settings.firestormAllyResistanceDuration());
        assertEquals(Duration.ofSeconds(40), settings.firestormCooldown());
    }

    @Test
    void rejectsOutOfRangeIgnitionChance() {
        ClassConfig config = new ClassConfig(
                OfficialClassIds.PYRO,
                path -> path.endsWith("ignite-chance") ? 1.1D : null);

        assertThrows(IllegalArgumentException.class, () -> PyroSettings.from(config));
    }
}
