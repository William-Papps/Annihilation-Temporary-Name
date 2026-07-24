package me.jadehypixel.annihilation.classes.impl.sniper;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SniperSettingsTest {
    @Test
    void defaultsMatchCurrentPublishedValuesAndIsolateRecoil() {
        SniperSettings settings = SniperSettings.from(
                new ClassConfig(OfficialClassIds.SNIPER, ignored -> null));

        assertEquals(1.0D, settings.fullDrawForce());
        assertEquals(2.5D, settings.velocityMultiplier());
        assertEquals(113.0D, settings.maximumRangeBlocks());
        assertEquals(2.0D, settings.recoilPitchDegrees());
        assertEquals(5, settings.standardDurabilityCost());
        assertEquals(2, settings.standardMinimumDurabilityCost());
        assertEquals(10, settings.infinityDurabilityCost());
        assertEquals(7, settings.infinityMinimumDurabilityCost());
        assertTrue(settings.preserveVanillaDamage());
    }

    @Test
    void acceptsValidatedOverrides() {
        SniperSettings settings = SniperSettings.from(new ClassConfig(
                OfficialClassIds.SNIPER,
                path -> switch (path.substring(path.lastIndexOf('.') + 1)) {
                    case "full-draw-force" -> 0.95D;
                    case "velocity-multiplier" -> 3.0D;
                    case "maximum-range-blocks" -> 150.0D;
                    case "recoil-pitch-degrees" -> 4.0D;
                    case "standard-cost" -> 6;
                    case "standard-minimum" -> 3;
                    case "infinity-cost" -> 12;
                    case "infinity-minimum" -> 8;
                    case "preserve-vanilla-damage" -> false;
                    default -> null;
                }));

        assertEquals(0.95D, settings.fullDrawForce());
        assertEquals(3.0D, settings.velocityMultiplier());
        assertEquals(150.0D, settings.maximumRangeBlocks());
        assertEquals(4.0D, settings.recoilPitchDegrees());
        assertEquals(6, settings.standardDurabilityCost());
        assertEquals(3, settings.standardMinimumDurabilityCost());
        assertEquals(12, settings.infinityDurabilityCost());
        assertEquals(8, settings.infinityMinimumDurabilityCost());
        assertFalse(settings.preserveVanillaDamage());
    }
}
