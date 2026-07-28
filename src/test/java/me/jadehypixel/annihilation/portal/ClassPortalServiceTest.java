package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassPortalServiceTest {
    private ServerMock server;
    private WorldMock world;
    private AtomicBoolean matchActive;
    private ClassPortalService service;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("arena");
        matchActive = new AtomicBoolean();
        service = new ClassPortalService(
                plugin,
                Map.of(TeamId.RED, new BlockBox(
                        world.getName(),
                        10, 11,
                        64, 66,
                        10, 10)),
                matchActive::get,
                ignored -> Optional.of(TeamId.RED),
                ignored -> world.getSpawnLocation(),
                ignored -> {
                });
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
}
