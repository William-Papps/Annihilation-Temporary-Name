package me.jadehypixel.annihilation.classes.impl.alchemist;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AlchemistSettingsTest {
    @Test
    void loadsCurrentWikiAndLatestOfficialBalanceValues() {
        AlchemistSettings settings = AlchemistSettings.from(new ClassConfig(
                OfficialClassIds.ALCHEMIST, ignored -> null));

        assertEquals(Duration.ofSeconds(90), settings.tomeCooldown());
        assertEquals(1, settings.tomeMinimumRewards());
        assertEquals(3, settings.tomeMaximumRewards());
        assertEquals(32, settings.tomeWeights().veryCommon());
        assertEquals(3, settings.tomeWeights().extremelyRare());
        assertEquals(0.5D, settings.standBrewTimeMultiplier());
        assertEquals(Duration.ofSeconds(80), settings.potionDurations().speed());
        assertEquals(Duration.ofSeconds(80), settings.potionDurations().strength());
        assertEquals(Duration.ofSeconds(80), settings.potionDurations().regeneration());
        assertEquals(Duration.ofMinutes(20), settings.potionDurations().invisibility());
        assertEquals(Duration.ofSeconds(90), settings.potionDurations().slowness());
        assertEquals(Duration.ofMinutes(3), settings.potionDurations().weakness());
    }

    @Test
    void rejectsInvalidRewardRangeAndWeightTotal() {
        ClassConfig invalidRange = new ClassConfig(
                OfficialClassIds.ALCHEMIST,
                Map.of(
                        "classes.alchemist.tome.minimum-rewards", 3,
                        "classes.alchemist.tome.maximum-rewards", 2)::get);
        assertThrows(IllegalArgumentException.class,
                () -> AlchemistSettings.from(invalidRange));

        ClassConfig invalidWeights = new ClassConfig(
                OfficialClassIds.ALCHEMIST,
                Map.of("classes.alchemist.tome.weights.junk", 14)::get);
        assertThrows(IllegalArgumentException.class,
                () -> AlchemistSettings.from(invalidWeights));
    }
}
