package me.jadehypixel.annihilation.map.workshop;

import me.jadehypixel.annihilation.config.ConfigurationManager;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapWorkshopServiceTest {
    @TempDir
    Path worldContainer;

    private ServerMock server;
    private PluginMock plugin;
    private WorldMock lobby;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        lobby = server.addSimpleWorld("lobby");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void createsAndDiscoversAnEntirelyVoidTwoTeamDraft() throws Exception {
        ConfigurationManager configurations = new ConfigurationManager(
                plugin.getDataFolder().toPath(),
                getClass().getClassLoader(),
                Logger.getAnonymousLogger());
        assertTrue(configurations.initialize().successful());
        MapWorkshopService workshops = new MapWorkshopService(
                plugin,
                configurations,
                () -> new Location(lobby, 0.5D, 64.0D, 0.5D),
                worldContainer);
        assertTrue(workshops.registeredMapIds().contains("siege-1v1"));

        MapWorkshopDraft draft = workshops.createVoid("empty-map", 2);

        assertEquals("empty-map", draft.id());
        assertEquals(
                "annihilation_workshop_empty-map",
                draft.worldName());
        assertTrue(workshops.isWorkshopWorld(
                server.getWorld(draft.worldName())));
        assertEquals(
                Material.AIR,
                server.getWorld(draft.worldName()).getBlockAt(0, 64, 0)
                        .getType());
        assertEquals(2, workshops.definition(
                server.getWorld(draft.worldName()))
                .orElseThrow()
                .teams()
                .size());
        assertTrue(draft.definitionFile().toFile().isFile());

        PlayerMock player = server.addPlayer();
        Location returnLocation = new Location(
                lobby, 12.5D, 70.0D, -4.5D);
        player.teleport(returnLocation);
        player.setGameMode(GameMode.SURVIVAL);
        player.setAllowFlight(false);
        workshops.enter(player, draft.id());
        assertEquals(GameMode.CREATIVE, player.getGameMode());
        assertTrue(player.getAllowFlight());

        workshops.leave(player);

        assertEquals(returnLocation, player.getLocation());
        assertEquals(GameMode.SURVIVAL, player.getGameMode());
        assertFalse(player.getAllowFlight());
    }

    @Test
    void cloneUsesMergedAnchorsMissingFromTheLegacyDiskDefinition()
            throws Exception {
        ConfigurationManager configurations = new ConfigurationManager(
                plugin.getDataFolder().toPath(),
                getClass().getClassLoader(),
                Logger.getAnonymousLogger());
        assertTrue(configurations.initialize().successful());
        Path source = plugin.getDataFolder().toPath()
                .resolve("maps/siege-1v1.yml");
        String legacy = Files.readString(source)
                .replaceAll(
                        "(?m)^\\s+defender-spawn:.*\\R",
                        "")
                .replaceAll(
                        "(?m)^\\s+rift-enemy-landing:.*\\R",
                        "");
        Files.writeString(source, legacy);

        MapWorkshopService workshops = new MapWorkshopService(
                plugin,
                configurations,
                () -> new Location(lobby, 0.5D, 64.0D, 0.5D),
                worldContainer);

        MapWorkshopDraft draft =
                workshops.cloneRegisteredMap("siege-1v1", "legacy-copy");
        var definition = workshops.definition(
                server.getWorld(draft.worldName())).orElseThrow();

        assertEquals(
                2873.5D,
                definition.requireTeam(
                        TeamId.RED)
                        .defenderSpawn()
                        .x());
        assertEquals(
                1,
                definition.requireTeam(TeamId.RED).spawns().size());
        assertEquals(
                2879.5D,
                definition.requireTeam(
                        TeamId.RED)
                        .riftEnemyLanding()
                        .x());
    }

    @Test
    void cloneRetargetsExistingPortalFeaturesToWorkshopWorld()
            throws Exception {
        ConfigurationManager configurations = new ConfigurationManager(
                plugin.getDataFolder().toPath(),
                getClass().getClassLoader(),
                Logger.getAnonymousLogger());
        assertTrue(configurations.initialize().successful());
        Path source = plugin.getDataFolder().toPath()
                .resolve("maps/siege-1v1.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(
                source.toFile());
        yaml.set(
                "teams.red.class-portal.world",
                "annihilation_siege_1v1");
        yaml.set(
                "boss-system.portals.central.world.name",
                "annihilation_siege_1v1");
        yaml.set(
                "boss-system.portals.central.world.uuid",
                "obsolete-workshop-unsafe-value");
        yaml.set("boss-system.portals.central.center.x", 1);
        yaml.set("boss-system.portals.central.center.y", 64);
        yaml.set("boss-system.portals.central.center.z", 1);
        yaml.save(source.toFile());

        MapWorkshopService workshops = new MapWorkshopService(
                plugin,
                configurations,
                () -> new Location(lobby, 0.5D, 64.0D, 0.5D),
                worldContainer);

        MapWorkshopDraft draft =
                workshops.cloneRegisteredMap("siege-1v1", "portal-copy");
        YamlConfiguration cloned = YamlConfiguration.loadConfiguration(
                draft.definitionFile().toFile());

        assertEquals(
                draft.worldName(),
                cloned.getString("teams.red.class-portal.world"));
        assertEquals(
                draft.worldName(),
                cloned.getString(
                        "boss-system.portals.central.world.name"));
        assertFalse(cloned.contains(
                "boss-system.portals.central.world.uuid"));
    }

    @Test
    void publicationRetargetsPortalFeaturesToPlayableWorld() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", "draft");
        yaml.set("world.name", "annihilation_workshop_draft");
        yaml.set(
                "teams.red.class-portal.world",
                "annihilation_workshop_draft");
        yaml.set(
                "boss-system.portals.central.world.name",
                "annihilation_workshop_draft");
        yaml.set(
                "boss-system.portals.central.world.uuid",
                "obsolete");
        yaml.set("workshop.kind", "copy");

        MapPublicationFiles.preparePublishedDefinition(
                yaml,
                "published-map",
                "Published Map");

        assertEquals("published-map", yaml.getString("id"));
        assertEquals(
                "annihilation_published_map",
                yaml.getString("world.name"));
        assertEquals(
                "annihilation_published_map",
                yaml.getString("teams.red.class-portal.world"));
        assertEquals(
                "annihilation_published_map",
                yaml.getString(
                        "boss-system.portals.central.world.name"));
        assertFalse(yaml.contains(
                "boss-system.portals.central.world.uuid"));
        assertFalse(yaml.contains("workshop"));
    }
}
