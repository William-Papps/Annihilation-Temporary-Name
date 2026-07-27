package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.config.ConfigurationManager;
import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.bukkit.configuration.file.YamlConfiguration;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapConfigurationSettingsTest {
    @TempDir
    Path directory;

    @BeforeAll
    static void startBukkitRegistry() {
        MockBukkit.mock();
    }

    @AfterAll
    static void stopBukkitRegistry() {
        MockBukkit.unmock();
    }

    @Test
    void loadsDedicatedDefenderAndRiftAnchors() {
        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        assertTrue(manager.initialize().successful());

        MapConfigurationSettings settings =
                MapConfigurationSettings.from(manager.active());

        TeamMapDefinition red = settings.activeMap().requireTeam(TeamId.RED);
        assertEquals(1, red.spawns().size());
        assertEquals(
                new MapPoint(2873.5D, 185.0625D, 3887.5D),
                red.defenderSpawn());
        assertEquals(
                new MapPoint(2879.5D, 185.0625D, 3866.5D),
                red.riftEnemyLanding());
    }

    @Test
    void publishedReplacementDoesNotInheritBundledAlternativeCoordinates()
            throws Exception {
        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        assertTrue(manager.initialize().successful());
        Path mapFile = directory.resolve("maps/siege-1v1.yml");
        YamlConfiguration operator =
                YamlConfiguration.loadConfiguration(mapFile.toFile());
        operator.set("teams.red.spawn.x", -164.5D);
        operator.set("teams.red.spawn.y", 82.0D);
        operator.set("teams.red.spawn.z", -118.5D);
        operator.set("teams.red.additional-spawns", null);
        operator.save(mapFile.toFile());

        assertTrue(manager.reload().successful());
        TeamMapDefinition red = MapConfigurationSettings
                .from(manager.active())
                .activeMap()
                .requireTeam(TeamId.RED);

        assertEquals(
                List.of(new MapPoint(-164.5D, 82.0D, -118.5D)),
                red.spawns());
    }
}
