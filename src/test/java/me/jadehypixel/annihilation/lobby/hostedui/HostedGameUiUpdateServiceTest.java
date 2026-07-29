package me.jadehypixel.annihilation.lobby.hostedui;

import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostedGameUiUpdateServiceTest {
    private ServerMock server;
    private HostedGuiSessionRegistry sessions;
    private ManualScheduler scheduler;
    private HostedGameUiUpdateService updates;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        sessions = new HostedGuiSessionRegistry();
        scheduler = new ManualScheduler();
        updates = new HostedGameUiUpdateService(
                sessions,
                scheduler,
                server::getPlayer,
                Clock.systemUTC(),
                Logger.getLogger("HostedGameUiUpdateServiceTest"));
    }

    @AfterEach
    void tearDown() {
        updates.close();
        MockBukkit.unmock();
    }

    @Test
    void refreshesAllViewersOfChangedGameButNotUnrelatedGame() {
        UUID changedGame = UUID.randomUUID();
        UUID otherGame = UUID.randomUUID();
        AtomicInteger firstRefreshes = new AtomicInteger();
        AtomicInteger secondRefreshes = new AtomicInteger();
        AtomicInteger unrelatedRefreshes = new AtomicInteger();

        track(server.addPlayer(), changedGame, firstRefreshes);
        track(server.addPlayer(), changedGame, secondRefreshes);
        track(server.addPlayer(), otherGame, unrelatedRefreshes);

        updates.publish(HostedGameStateChange.game(
                changedGame,
                HostedGameStateChangeType.PLAYER_JOINED,
                2L));
        scheduler.runNext();

        assertEquals(1, firstRefreshes.get());
        assertEquals(1, secondRefreshes.get());
        assertEquals(0, unrelatedRefreshes.get());
    }

    @Test
    void coalescesSameTickChangesAndKeepsHighestRevision() {
        UUID gameId = UUID.randomUUID();
        AtomicInteger refreshes = new AtomicInteger();
        PlayerMock viewer = server.addPlayer();
        HostedGuiSession session = track(
                viewer, gameId, refreshes);
        session.page(3);
        session.filter("captains");

        updates.publish(HostedGameStateChange.game(
                gameId,
                HostedGameStateChangeType.TEAM_CHANGED,
                4L));
        updates.publish(HostedGameStateChange.game(
                gameId,
                HostedGameStateChangeType.CAPTAIN_CHANGED,
                7L));

        assertEquals(1, scheduler.size());
        scheduler.runNext();
        assertEquals(1, refreshes.get());
        assertEquals(7L, session.renderedRevision());
        assertEquals(3, session.page());
        assertEquals("captains", session.filter());
        assertSame(
                session.inventory(),
                viewer.getOpenInventory().getTopInventory());
    }

    @Test
    void closedOrReplacedInventoryIsRemovedWithoutRefresh() {
        UUID gameId = UUID.randomUUID();
        AtomicInteger refreshes = new AtomicInteger();
        PlayerMock viewer = server.addPlayer();
        track(viewer, gameId, refreshes);
        viewer.closeInventory();

        updates.publish(HostedGameStateChange.game(
                gameId,
                HostedGameStateChangeType.FULL_REFRESH,
                2L));
        scheduler.runNext();

        assertEquals(0, refreshes.get());
        assertEquals(0, sessions.size());
    }

    @Test
    void sessionRebindsPaperWrappersWithTheSameMenuHolder() {
        TestHolder holder = new TestHolder();
        Inventory original = Bukkit.createInventory(holder, 9);
        holder.inventory = original;
        Inventory paperWrapper = Bukkit.createInventory(holder, 9);
        HostedGuiSession session = new HostedGuiSession(
                UUID.randomUUID(),
                HostedGuiType.HOST_CONTROLS,
                HostedGuiScope.game(UUID.randomUUID()),
                original,
                0,
                null,
                "",
                1L,
                Instant.EPOCH,
                (ignored, refresh) -> {
                });

        assertTrue(session.matches(paperWrapper));
        session.bindInventory(paperWrapper);

        assertSame(paperWrapper, session.inventory());
    }

    private static final class TestHolder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private HostedGuiSession track(
            PlayerMock viewer,
            UUID gameId,
            AtomicInteger refreshes
    ) {
        Inventory inventory = Bukkit.createInventory(null, 9);
        viewer.openInventory(inventory);
        HostedGuiSession session = new HostedGuiSession(
                viewer.getUniqueId(),
                HostedGuiType.HOST_CONTROLS,
                HostedGuiScope.game(gameId),
                inventory,
                0,
                null,
                "",
                1L,
                Instant.EPOCH,
                (ignored, refresh) ->
                        refreshes.incrementAndGet());
        updates.track(session);
        return session;
    }

    private static final class ManualScheduler
            implements HostedGameUiUpdateService.TickScheduler {
        private final Queue<Runnable> actions = new ArrayDeque<>();

        @Override
        public void nextTick(Runnable action) {
            actions.add(action);
        }

        @Override
        public boolean primaryThread() {
            return true;
        }

        private int size() {
            return actions.size();
        }

        private void runNext() {
            actions.remove().run();
        }
    }
}
