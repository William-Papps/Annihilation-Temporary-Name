package me.jadehypixel.annihilation.classes.impl.acrobat;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AcrobatSettingsTest {
    @Test
    void loadsCurrentWikiValuesAndDocumentedVectorDefaults() {
        AcrobatSettings settings = AcrobatSettings.from(new ClassConfig(
                OfficialClassIds.ACROBAT, ignored -> null));

        assertEquals(Duration.ofSeconds(8), settings.jumpCooldown());
        assertEquals(1.0D, settings.horizontalVelocity());
        assertEquals(1.0D, settings.verticalVelocity());
        assertEquals(7, settings.minimumFoodLevel());
        assertEquals(0.9F, settings.jumpSoundVolume());
        assertEquals(1.15F, settings.jumpSoundPitch());
    }

    @Test
    void rejectsFoodLevelsOutsideTheVanillaRange() {
        ClassConfig config = new ClassConfig(
                OfficialClassIds.ACROBAT,
                Map.of("classes.acrobat.minimum-food-level", 21)::get);

        assertThrows(IllegalArgumentException.class, () -> AcrobatSettings.from(config));
    }
}
