package me.jadehypixel.annihilation.classes.impl.lumberjack;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LumberjackSettingsTest {
    @Test
    void canonicalDefaultsMatchTheCurrentOfficialWikiIndex() {
        LumberjackSettings settings = LumberjackSettings.from(
                new ClassConfig(OfficialClassIds.LUMBERJACK, ignored -> null));

        assertEquals(0.80D, settings.extraLogChance());
        assertEquals(1.0D, settings.axeBonusDamage());
        assertEquals(Duration.ofSeconds(15), settings.bruteForceDuration());
        assertEquals(Duration.ofSeconds(45), settings.bruteForceCooldown());
        assertEquals(3, settings.woodGoldDurabilityDamage());
        assertEquals(6, settings.stoneDurabilityDamage());
        assertEquals(9, settings.ironDurabilityDamage());
        assertEquals(12, settings.diamondNetheriteDurabilityDamage());
    }

    @Test
    void rejectsCooldownShorterThanTheActiveDuration() {
        ClassConfig config = new ClassConfig(
                OfficialClassIds.LUMBERJACK,
                path -> path.endsWith("cooldown-seconds") ? 10 : null);

        assertThrows(IllegalArgumentException.class, () -> LumberjackSettings.from(config));
    }
}
