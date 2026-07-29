package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.Material;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassPortalServiceTest {
    private ServerMock server;
    private WorldMock world;
    private AtomicBoolean matchActive;
    private ClassPortalService service;
    private UUID gameId;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("arena");
        matchActive = new AtomicBoolean();
        gameId = UUID.randomUUID();
        service = new ClassPortalService(
                plugin,
                ignored -> Optional.of(gameId),
                ignored -> matchActive.get(),
                (ignoredGame, ignoredPlayer) ->
                        Optional.of(TeamId.RED),
                (ignoredGame, ignoredTeam) ->
                        world.getSpawnLocation(),
                ignored -> {
                });
        world.getBlockAt(10, 65, 10)
                .setType(Material.NETHER_PORTAL);
        service.register(
                gameId,
                world.getName(),
                Map.of(TeamId.RED, new BlockBox(
                        "coastal-template",
                        10, 11,
                        64, 66,
                        10, 10)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void onlyExemptsConfiguredPortalWhileMatchIsActive() {
        Location configured = new Location(world, 10.0D, 65.0D, 10.0D);
        Location ordinary = new Location(world, 20.0D, 65.0D, 20.0D);

        assertFalse(service.willHandlePortal(configured));
        matchActive.set(true);
        assertTrue(service.willHandlePortal(configured));
        assertFalse(service.willHandlePortal(ordinary));
    }

    @Test
    void retargetsTemplatePortalToClonedWorld() {
        ClassPortalService.Validation validation = service.register(
                gameId,
                world.getName(),
                Map.of(TeamId.RED, new BlockBox(
                        "immutable-template",
                        10, 10,
                        65, 65,
                        10, 10)));

        matchActive.set(true);
        assertTrue(validation.valid());
        assertTrue(service.willHandlePortal(
                new Location(world, 10, 65, 10)));
    }
}
