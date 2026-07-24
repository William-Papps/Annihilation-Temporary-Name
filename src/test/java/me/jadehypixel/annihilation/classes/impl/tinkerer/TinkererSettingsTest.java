package me.jadehypixel.annihilation.classes.impl.tinkerer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TinkererSettingsTest {
    @Test
    void defaultsMatchCurrentWikiDurationsAndProvisionalExperience() {
        TinkererSettings settings = TinkererSettings.from(new ClassConfig(
                OfficialClassIds.TINKERER, ignored -> null));

        assertEquals(45, settings.speedOneSeconds());
        assertEquals(45, settings.hasteOneSeconds());
        assertEquals(20, settings.speedTwoSeconds());
        assertEquals(20, settings.hasteTwoSeconds());
        assertEquals(15, settings.absorptionSeconds());
        assertEquals(1, settings.experiencePerNewBuff());
    }

    @Test
    void rejectsNonPositivePadDuration() {
        assertThrows(IllegalArgumentException.class, () -> TinkererSettings.from(
                new ClassConfig(OfficialClassIds.TINKERER,
                        path -> path.endsWith("pads.gold.duration-seconds") ? 0 : null)));
    }
}
