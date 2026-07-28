package me.jadehypixel.annihilation.rank;

import me.jadehypixel.annihilation.config.ConfigurationManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.nio.file.Path;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankProgressionSettingsTest {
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
    void loadsTheRequestedDefaultRewardPolicy() {
        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        assertTrue(manager.initialize().successful());

        RankProgressionSettings settings =
                RankProgressionSettings.from(manager.active());

        assertTrue(settings.enabled());
        assertEquals(18L, settings.playerKill());
        assertEquals(8L, settings.assist());
        assertEquals(7L, settings.defensiveKillBonus());
        assertEquals(3L, settings.nexusDamagePerHealth());
        assertEquals(90L, settings.nexusDamageMatchCap());
        assertEquals(750L, settings.maximumPerMatch());
        assertEquals(0.20D, settings.minimumAssistDamageFraction(), 0.000_001D);
        assertEquals(java.util.List.of(1.0D, 1.0D, 0.5D, 0.5D, 0.0D),
                settings.repeatedKillScales());
        assertEquals(50.0D, settings.defensiveKillRadius());
    }
}
