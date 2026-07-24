package me.jadehypixel.annihilation.classes.impl.succubus;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SuccubusSettingsTest {
    @Test
    void defaultsMatchTheCurrentWikiRevision() {
        SuccubusSettings settings = SuccubusSettings.from(
                new ClassConfig(OfficialClassIds.SUCCUBUS, ignored -> null));

        assertEquals(0.30D, settings.executeHealthFraction());
        assertEquals(Duration.ofSeconds(60), settings.abilityCooldown());
        assertEquals(5, settings.healthDisplayRefreshTicks());
    }

    @Test
    void acceptsValidatedConfigurationOverrides() {
        SuccubusSettings settings = SuccubusSettings.from(new ClassConfig(
                OfficialClassIds.SUCCUBUS,
                path -> path.endsWith("health-display.refresh-ticks") ? 2 : null));

        assertEquals(2, settings.healthDisplayRefreshTicks());
    }
}
