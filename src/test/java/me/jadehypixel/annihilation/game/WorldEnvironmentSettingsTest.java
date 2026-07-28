package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.config.ConfigurationManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldEnvironmentSettingsTest {
    @TempDir
    Path directory;

    @Test
    void bundledDefaultsDisableVanillaEnvironmentFeatures() {
        ConfigurationManager manager = new ConfigurationManager(
                directory,
                getClass().getClassLoader(),
                Logger.getAnonymousLogger());
        assertTrue(manager.initialize().successful());

        WorldEnvironmentSettings settings =
                WorldEnvironmentSettings.from(manager.active());

        assertFalse(settings.netherEnabled());
        assertFalse(settings.endEnabled());
        assertFalse(settings.minecraftAdvancementsEnabled());
        assertFalse(settings.fireSpreadEnabled());
        assertFalse(settings.naturalCreatureSpawningEnabled());
    }
}
