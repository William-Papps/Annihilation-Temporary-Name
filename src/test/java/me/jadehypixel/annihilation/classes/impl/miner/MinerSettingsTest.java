package me.jadehypixel.annihilation.classes.impl.miner;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MinerSettingsTest {
    @Test
    void canonicalDefaultsMatchTheCurrentOfficialWiki() {
        MinerSettings settings = MinerSettings.from(
                new ClassConfig(OfficialClassIds.MINER, ignored -> null));

        assertEquals(0.67D, settings.passiveDoubleChance());
        assertEquals(Duration.ofSeconds(10), settings.goldRushDuration());
        assertEquals(Duration.ofSeconds(60), settings.goldRushCooldown());
        assertEquals(0.67D, settings.goldRushTripleChance());
        assertEquals(0.20D, settings.goldRushCoalChance());
        assertEquals(16, settings.blastFurnaceInterval());
    }

    @Test
    void rejectsAConfiguredCooldownShorterThanTheActiveEffect() {
        ClassConfig config = new ClassConfig(
                OfficialClassIds.MINER,
                path -> path.endsWith("cooldown-seconds") ? 5 : null);

        assertThrows(IllegalArgumentException.class, () -> MinerSettings.from(config));
    }
}
