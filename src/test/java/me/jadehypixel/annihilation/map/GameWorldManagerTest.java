package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameWorldManagerTest {
    @TempDir
    Path worldContainer;

    private ServerMock server;
    private WorldMock lobby;
    private FakeWorldRuntime runtime;
    private MapTemplateRegistry templates;
    private byte[] archive;

    @BeforeEach
    void setUp() throws IOException {
        server = MockBukkit.mock();
        lobby = server.addSimpleWorld("lobby");
        runtime = new FakeWorldRuntime(server);
        templates = new MapTemplateRegistry(
                List.of(template("siege-1v1", true)), "siege-1v1");
        archive = validArchive();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void createsIndependentDisposableWorldsAndDeletesOnlyTheCompletedOne() {
        GameWorldManager manager = manager((world, definition) ->
                assertEquals(world.getName(), definition.worldName()));
        GameInstance first = game("public-1");
        GameInstance second = game("hosted-1");

        World firstWorld = manager.create(first);
        World secondWorld = manager.create(second);

        assertNotEquals(firstWorld.getName(), secondWorld.getName());
        assertEquals(2, manager.worlds().size());
        assertTrue(Files.isDirectory(worldContainer.resolve(first.worldId())));
        assertTrue(Files.isDirectory(worldContainer.resolve(second.worldId())));

        manager.destroy(first.id());

        assertTrue(manager.find(first.id()).isEmpty());
        assertTrue(manager.find(second.id()).isPresent());
        assertFalse(Files.exists(worldContainer.resolve(first.worldId())));
        assertTrue(Files.isDirectory(worldContainer.resolve(second.worldId())));
        assertEquals(List.of(first.worldId()), runtime.unloadedWorlds);

        manager.close();
        assertFalse(Files.exists(worldContainer.resolve(second.worldId())));
        assertTrue(manager.worlds().isEmpty());
    }

    @Test
    void failedValidationRollsBackFilesAndNeverRegistersTheGame() {
        GameWorldManager manager = manager((world, definition) -> {
            throw new IllegalStateException("invalid nexus");
        });
        GameInstanceManager games = new GameInstanceManager();
        GameInstanceProvisioner provisioner =
                new GameInstanceProvisioner(games, manager);
        GameInstance candidate = game("broken");

        GameWorldManager.GameWorldException failure = assertThrows(
                GameWorldManager.GameWorldException.class,
                () -> provisioner.provision(candidate));

        assertTrue(failure.getMessage().contains(candidate.worldId()));
        assertEquals(0, games.size());
        assertTrue(games.findByWorld(candidate.worldId()).isEmpty());
        assertTrue(manager.worlds().isEmpty());
        assertFalse(Files.exists(worldContainer.resolve(candidate.worldId())));
        assertEquals(List.of(candidate.worldId()), runtime.unloadedWorlds);
    }

    @Test
    void registrationFailureAlsoRollsBackTheDisposableWorld() {
        GameWorldManager manager = manager((world, definition) -> {
        });
        GameInstanceManager games = new GameInstanceManager();
        GameInstance first = game("same-display");
        games.register(first);
        GameInstance duplicateDisplay = game("same-display");
        GameInstanceProvisioner provisioner =
                new GameInstanceProvisioner(games, manager);

        assertThrows(IllegalArgumentException.class,
                () -> provisioner.provision(duplicateDisplay));

        assertEquals(1, games.size());
        assertTrue(games.find(first.id()).isPresent());
        assertTrue(manager.find(duplicateDisplay.id()).isEmpty());
        assertFalse(Files.exists(
                worldContainer.resolve(duplicateDisplay.worldId())));
    }

    @Test
    void duplicateUuidProvisionFailureDoesNotRemoveTheExistingGame() {
        GameWorldManager manager = manager((world, definition) -> {
        });
        GameInstanceManager games = new GameInstanceManager();
        GameInstance existing = game("existing");
        games.register(existing);
        GameInstance duplicateUuid = GameInstance.builder(GameCategory.PUBLIC)
                .id(existing.id())
                .displayId("duplicate")
                .mapTemplateId("siege-1v1")
                .worldId(existing.worldId())
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .lifecycle(GameLifecycleState.LOBBY)
                .build();
        GameInstanceProvisioner provisioner =
                new GameInstanceProvisioner(games, manager);

        assertThrows(IllegalArgumentException.class,
                () -> provisioner.provision(duplicateUuid));

        assertEquals(1, games.size());
        assertTrue(games.find(existing.id()).isPresent());
        assertTrue(manager.worlds().isEmpty());
        assertFalse(Files.exists(
                worldContainer.resolve(duplicateUuid.worldId())));
    }

    @Test
    void refusesToDeleteFilesWhenPaperCannotUnloadTheWorld() {
        runtime.allowUnload = false;
        GameWorldManager manager = manager((world, definition) -> {
        });
        GameInstance game = game("unload-refused");
        manager.create(game);

        assertThrows(GameWorldManager.GameWorldException.class,
                () -> manager.destroy(game.id()));

        assertTrue(manager.find(game.id()).isPresent());
        assertTrue(Files.isDirectory(worldContainer.resolve(game.worldId())));
    }

    @Test
    void rejectsWorldLifecycleCallsOutsideTheServerThread() {
        runtime.serverThread = false;
        GameWorldManager manager = manager((world, definition) -> {
        });
        GameInstance game = game("wrong-thread");

        assertThrows(IllegalStateException.class, () -> manager.create(game));
        assertFalse(Files.exists(worldContainer.resolve(game.worldId())));
    }

    private GameWorldManager manager(GameWorldManager.WorldValidator validator) {
        return new GameWorldManager(
                templates,
                worldContainer,
                ignored -> new ByteArrayInputStream(archive),
                runtime,
                validator,
                () -> new Location(lobby, 0.5D, 65.0D, 0.5D));
    }

    private GameInstance game(String displayId) {
        UUID id = UUID.randomUUID();
        return GameInstance.builder(GameCategory.PUBLIC)
                .id(id)
                .displayId(displayId)
                .mapTemplateId("siege-1v1")
                .worldId(GameWorldManager.worldIdFor("siege-1v1", id))
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .lifecycle(GameLifecycleState.LOBBY)
                .build();
    }

    private static MapTemplate template(String id, boolean enabled) {
        GameMapDefinition definition = new GameMapDefinition(
                id,
                "Siege 1v1",
                "source_siege",
                new MapPoint(0.5D, 64.0D, 0.5D),
                List.of(MapRegion.verticalColumn(-20, 20, -20, 20)),
                255,
                List.of(
                        team(TeamId.RED, -10),
                        team(TeamId.BLUE, 10)),
                List.of());
        return new MapTemplate(
                id, definition.displayName(), "maps/" + id + ".zip",
                definition, enabled);
    }

    private static TeamMapDefinition team(TeamId team, int x) {
        return new TeamMapDefinition(
                team,
                new MapPoint(x + 0.5D, 65.0D, 0.5D),
                new MapBlockPosition(x, 60, 0),
                List.of(MapRegion.verticalColumn(x - 2, x + 2, -2, 2)));
    }

    private static byte[] validArchive() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            add(zip, "level.dat", "level");
            add(zip, "region/r.0.0.mca", "region");
        }
        return bytes.toByteArray();
    }

    private static void add(
            ZipOutputStream zip,
            String name,
            String value
    ) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(value.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static final class FakeWorldRuntime
            implements GameWorldManager.WorldRuntime {
        private final ServerMock server;
        private final Map<String, World> loaded = new LinkedHashMap<>();
        private final List<String> unloadedWorlds = new java.util.ArrayList<>();
        private boolean serverThread = true;
        private boolean allowUnload = true;

        private FakeWorldRuntime(ServerMock server) {
            this.server = server;
        }

        @Override
        public boolean isServerThread() {
            return serverThread;
        }

        @Override
        public Optional<World> loaded(String worldId) {
            return Optional.ofNullable(loaded.get(worldId));
        }

        @Override
        public World load(String worldId) {
            World world = server.addSimpleWorld(worldId);
            loaded.put(worldId, world);
            return world;
        }

        @Override
        public List<? extends Player> players(World world) {
            return List.of();
        }

        @Override
        public boolean teleport(Player player, Location destination) {
            return player.teleport(destination);
        }

        @Override
        public boolean unload(World world) {
            if (!allowUnload) {
                return false;
            }
            loaded.remove(world.getName());
            unloadedWorlds.add(world.getName());
            return true;
        }
    }
}
