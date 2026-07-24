package me.jadehypixel.annihilation.classes.impl.warrior;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WarriorSettingsTest {
    @Test
    void officialDurationAndHealingUseProvisionalSixtySecondCooldown() {
        WarriorSettings settings = WarriorSettings.from(new ClassConfig(
                OfficialClassIds.WARRIOR, ignored -> null));

        assertEquals(Duration.ofSeconds(12), settings.frenzyDuration());
        assertEquals(Duration.ofSeconds(60), settings.frenzyCooldown());
        assertEquals(Duration.ofSeconds(4), settings.healInterval());
        assertEquals(2.0D, settings.healAmount());
        assertEquals(3, settings.healCount());
    }

    @Test
    void rejectsHealingIntervalsThatCannotProduceWholeOfficialTicks() {
        ClassConfig config = new ClassConfig(
                OfficialClassIds.WARRIOR,
                Map.of("classes.warrior.frenzy.heal-interval-seconds", 5)::get);

        assertThrows(IllegalArgumentException.class, () -> WarriorSettings.from(config));
    }
}
