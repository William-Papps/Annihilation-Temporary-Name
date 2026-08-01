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
        assertEquals(4, red.spawns().size());
        assertEquals(
                new MapPoint(-172.58850497017812D, 75.0D, -114.45061607885482D),
                red.defenderSpawn());
        assertEquals(
                new MapPoint(-26.037182376325337D, 77.0D, -75.58251218407742D),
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
        operator.set("teams.red.additional-spawns", List.of());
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

    @Test
    void loadsMapWideProtectedRegions() throws Exception {
        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        assertTrue(manager.initialize().successful());
        Path mapFile = directory.resolve("maps/siege-1v1.yml");
        YamlConfiguration operator =
                YamlConfiguration.loadConfiguration(mapFile.toFile());
        operator.set("protected-regions.mid.minimum.x", 2940);
        operator.set("protected-regions.mid.maximum.x", 2942);
        operator.set("protected-regions.mid.minimum.y", 140);
        operator.set("protected-regions.mid.maximum.y", 142);
        operator.set("protected-regions.mid.minimum.z", 4060);
        operator.set("protected-regions.mid.maximum.z", 4062);
        operator.save(mapFile.toFile());

        var reload = manager.reload();
        assertTrue(reload.successful(), () -> reload.problems().toString());
        assertTrue(reload.problems().isEmpty(), () -> reload.problems().toString());
        GameMapDefinition map = MapConfigurationSettings
                .from(manager.active())
                .activeMap();

        assertTrue(map.isProtected(2941, 141, 4061));
        assertEquals(List.of(new MapRegion(2940, 2942, 140, 142, 4060, 4062)),
                map.protectedRegions());
    }

    @Test
    void runtimeRetargetPreservesLobbyAndTemplateCoordinates() {
        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        assertTrue(manager.initialize().successful());
        MapConfigurationSettings source =
                MapConfigurationSettings.from(manager.active());

        MapConfigurationSettings runtime =
                source.inActiveWorld("anni_siege-1v1_0123456789ab");

        assertEquals(source.lobbyWorld(), runtime.lobbyWorld());
        assertEquals(source.votingWorld(), runtime.votingWorld());
        assertEquals("annihilation_siege_1v1",
                source.activeMap().worldName());
        assertEquals("anni_siege-1v1_0123456789ab",
                runtime.activeMap().worldName());
        assertEquals(source.activeMap().center(), runtime.activeMap().center());
    }
}
