package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.config.ConfigurationManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlobalGameplaySettingsTest {
    @TempDir
    Path directory;

    @Test
    void bundledDefaultsReproduceCurrentGlobalConstants() {
        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        assertTrue(manager.initialize().successful());

        GlobalGameplaySettings settings = GlobalGameplaySettings.from(manager.active());

        assertEquals(120, settings.lobbyCapacity());
        assertEquals(75, settings.maximumNexusHealth());
        assertEquals(5, settings.killXp());
        assertEquals(12, settings.bowKillXp());
        assertEquals(Duration.ofSeconds(5), settings.combatTag());
        assertEquals(600, settings.phaseDurationSeconds(GamePhase.PHASE_4));
        assertEquals(50.0D, settings.bossMaximumHealth());
        assertEquals(0.025D, settings.fairyArmorDamagePenaltyPerPiece());
    }
}
