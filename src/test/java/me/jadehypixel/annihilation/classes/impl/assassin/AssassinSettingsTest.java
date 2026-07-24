package me.jadehypixel.annihilation.classes.impl.assassin;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AssassinSettingsTest {
    @Test
    void canonicalDefaultsMatchCurrentOfficialDurations() {
        AssassinSettings settings = AssassinSettings.from(
                new ClassConfig(OfficialClassIds.ASSASSIN, ignored -> null));

        assertEquals(Duration.ofSeconds(6), settings.leapDuration());
        assertEquals(Duration.ofSeconds(24), settings.leapCooldown());
        assertEquals(Duration.ofSeconds(8), settings.killCooldownReduction());
        assertEquals(2.1D, settings.horizontalVelocity());
        assertEquals(0.65D, settings.baseVerticalVelocity());
        assertEquals(1.1D, settings.upwardLookContribution());
    }

    @Test
    void rejectsCooldownShorterThanDurationAndOversizedReduction() {
        ClassConfig shortCooldown = new ClassConfig(
                OfficialClassIds.ASSASSIN,
                path -> path.endsWith("cooldown-seconds") ? 5 : null);
        assertThrows(IllegalArgumentException.class, () -> AssassinSettings.from(shortCooldown));

        ClassConfig largeReduction = new ClassConfig(
                OfficialClassIds.ASSASSIN,
                path -> path.endsWith("kill-reduction-seconds") ? 41 : null);
        assertThrows(IllegalArgumentException.class, () -> AssassinSettings.from(largeReduction));
    }
}
