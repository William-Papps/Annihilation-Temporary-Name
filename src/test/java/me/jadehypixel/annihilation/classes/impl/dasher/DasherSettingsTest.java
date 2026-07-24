package me.jadehypixel.annihilation.classes.impl.dasher;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DasherSettingsTest {
    @Test
    void defaultsMatchCurrentOfficialDistancesBandsAndCooldown() {
        DasherSettings settings = DasherSettings.from(
                new ClassConfig(OfficialClassIds.DASHER, ignored -> null));

        assertEquals(5.0D, settings.minimumDistance());
        assertEquals(20.0D, settings.maximumDistance());
        assertEquals(10.0D, settings.emeraldMaximumDistance());
        assertEquals(15.0D, settings.goldMaximumDistance());
        assertEquals(1.0D, settings.cooldownSecondsPerBlock());
        assertEquals(2, settings.previewRefreshTicks());
    }

    @Test
    void rejectsCrossFieldBandAndRangeInconsistency() {
        assertThrows(IllegalArgumentException.class, () -> DasherSettings.from(new ClassConfig(
                OfficialClassIds.DASHER,
                path -> path.endsWith("blink.maximum-distance-blocks") ? 8.0D : null)));
    }
}
