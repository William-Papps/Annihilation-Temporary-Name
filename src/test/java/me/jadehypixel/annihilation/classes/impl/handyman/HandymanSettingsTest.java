package me.jadehypixel.annihilation.classes.impl.handyman;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import me.jadehypixel.annihilation.game.GamePhase;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HandymanSettingsTest {
    @Test
    void loadsCurrentOfficialRepairProbabilities() {
        HandymanSettings settings = HandymanSettings.from(new ClassConfig(
                OfficialClassIds.HANDYMAN, ignored -> null));

        assertEquals(0.0D, settings.chance(GamePhase.PHASE_1));
        assertEquals(0.25D, settings.chance(GamePhase.PHASE_2));
        assertEquals(0.20D, settings.chance(GamePhase.PHASE_3));
        assertEquals(0.15D, settings.chance(GamePhase.PHASE_4));
        assertEquals(0.10D, settings.chance(GamePhase.PHASE_5));
    }

    @Test
    void rejectsOutOfRangeRepairProbability() {
        ClassConfig config = new ClassConfig(
                OfficialClassIds.HANDYMAN,
                Map.of("classes.handyman.repair-chance.phase-2", 1.01D)::get);

        assertThrows(IllegalArgumentException.class, () -> HandymanSettings.from(config));
    }
}
