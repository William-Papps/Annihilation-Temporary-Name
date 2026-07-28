package me.jadehypixel.annihilation.boss;

import me.jadehypixel.annihilation.config.ConfigurationManager;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BossSystemSettingsTest {
    @TempDir
    Path directory;

    @BeforeAll
    static void startRegistry() {
        MockBukkit.mock();
    }

    @AfterAll
    static void stopRegistry() {
        MockBukkit.unmock();
    }

    @Test
    void bundledDefaultsLoadAsTypedBossDefinitions() {
        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        assertTrue(manager.initialize().successful());

        BossSystemSettings settings = BossSystemSettings.from(manager.active());

        assertTrue(settings.enabled());
        assertEquals(4, settings.activationPhase());
        assertEquals(Duration.ofMinutes(5), settings.cooldown());
        assertEquals(Duration.ofSeconds(10), settings.returnDelay());
        assertEquals(List.of("central", "secondary"), settings.enabledPortalIds());
        assertEquals(EntityType.IRON_GOLEM,
                settings.definitions().get(BossType.FIRWEN).entityType());
        assertEquals(EntityType.WITHER,
                settings.definitions().get(BossType.THE_WITHER).entityType());
        assertFalse(settings.autoCreateTestWorld());
    }
}
