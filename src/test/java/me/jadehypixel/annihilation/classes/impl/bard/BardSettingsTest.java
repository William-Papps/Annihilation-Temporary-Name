package me.jadehypixel.annihilation.classes.impl.bard;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BardSettingsTest {
    @Test
    void defaultsReconcileCurrentWikiAndPublishedUpdateValues() {
        BardSettings settings = BardSettings.from(new ClassConfig(
                OfficialClassIds.BARD, ignored -> null));

        assertEquals(15.0D, settings.effectRadius());
        assertEquals(1.5D, settings.intimidateAttackDamagePenalty());
        assertEquals(Duration.ofSeconds(20), settings.friendlyEffectDuration());
        assertEquals(Duration.ofSeconds(10), settings.hostileEffectDuration());
        assertEquals(Duration.ofSeconds(30), settings.songCooldown());
        assertEquals(Duration.ofSeconds(12), settings.switchCooldown());
        assertEquals(Duration.ofSeconds(10), settings.ownerReplacementCooldown());
        assertEquals(Duration.ofSeconds(30), settings.enemyReplacementCooldown());
        assertEquals(5, settings.effectPeriodTicks());
        assertEquals(10, settings.particlePeriodTicks());
    }

    @Test
    void validatesConfigurationBounds() {
        assertThrows(IllegalArgumentException.class, () -> BardSettings.from(
                new ClassConfig(OfficialClassIds.BARD,
                        path -> path.endsWith("effects.radius") ? 0.0D : null)));
        assertThrows(IllegalArgumentException.class, () -> BardSettings.from(
                new ClassConfig(OfficialClassIds.BARD,
                        path -> path.endsWith("cooldowns.song-seconds") ? 0 : null)));
        assertThrows(IllegalArgumentException.class, () -> BardSettings.from(
                new ClassConfig(OfficialClassIds.BARD,
                        path -> path.endsWith("effects.period-ticks") ? 0 : null)));
    }
}
