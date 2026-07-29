package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameStateChange;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameStateChangeType;
import me.jadehypixel.annihilation.presentation.MenuDefinition;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameUiUpdateService;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiSessionRegistry;
import net.kyori.adventure.text.Component;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.time.Clock;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameBrowserControllerTest {
    private ServerMock server;
    private PlayerMock player;
    private GameInstanceManager games;
    private GameBrowserController controller;
    private HostedGameUiUpdateService updates;
    private AtomicInteger votingSelections;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        player = server.addPlayer();
        games = new GameInstanceManager();
        games.register(LobbyTestFixtures.publicGame(GameLifecycleState.LOBBY));
        votingSelections = new AtomicInteger();
        updates = new HostedGameUiUpdateService(
                        new HostedGuiSessionRegistry(),
                        new HostedGameUiUpdateService.TickScheduler() {
                            @Override
                            public void nextTick(Runnable action) {
                                action.run();
                            }

                            @Override
                            public boolean primaryThread() {
                                return true;
                            }
                        },
                        server::getPlayer,
                        Clock.systemUTC(),
                        Logger.getLogger("test"));
        controller = new GameBrowserController(
                plugin,
                new GameBrowserDirectory(games, LobbyTestFixtures.maps()),
                () -> new MenuDefinition(
                        "game-browser",
                        Component.text("Game Browser"),
                        3,
                        List.of(10, 11),
                        Map.of()),
                ignored -> false,
                ignored -> "Host",
                (selectedPlayer, selectedGame) ->
                        votingSelections.incrementAndGet(),
                (selectedPlayer, selectedGame) -> {
                },
                updates,
                Clock.systemUTC());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void selectsOnlyThePdcBackedTopInventoryEntry() {
        controller.open(player);
        InventoryClickEvent click = click(10);

        controller.onClick(click);

        assertTrue(click.isCancelled());
        assertEquals(1, votingSelections.get());
    }

    @Test
    void rejectsAStaleEntryAfterItsGameIsRemoved() {
        controller.open(player);
        GameInstance game = games.games().getFirst();
        games.remove(game.id());
        InventoryClickEvent click = click(10);

        controller.onClick(click);

        assertTrue(click.isCancelled());
        assertEquals(0, votingSelections.get());
    }

    @Test
    void cancelsShiftClicksFromThePlayerInventory() {
        controller.open(player);
        int firstPlayerInventorySlot =
                player.getOpenInventory().getTopInventory().getSize();
        InventoryClickEvent click = new InventoryClickEvent(
                player.getOpenInventory(),
                InventoryType.SlotType.CONTAINER,
                firstPlayerInventorySlot,
                ClickType.SHIFT_LEFT,
                InventoryAction.MOVE_TO_OTHER_INVENTORY);

        controller.onClick(click);

        assertTrue(click.isCancelled());
        assertEquals(0, votingSelections.get());
    }

    @Test
    void createdGameAppearsWithoutReopeningBrowser() {
        controller.open(player);
        Inventory original =
                player.getOpenInventory().getTopInventory();
        GameInstance hosted = games.register(
                LobbyTestFixtures.hostedGame(
                        UUID.randomUUID(),
                        me.jadehypixel.annihilation.game.instance
                                .GameVisibility.PUBLIC));

        updates.publish(HostedGameStateChange.game(
                hosted.id(),
                HostedGameStateChangeType.GAME_CREATED,
                hosted.uiRevision()));

        assertSame(
                original,
                player.getOpenInventory().getTopInventory());
        assertTrue(java.util.stream.Stream.of(
                        original.getItem(10),
                        original.getItem(11))
                .filter(java.util.Objects::nonNull)
                .anyMatch(item -> item.getType()
                        == org.bukkit.Material.BLAZE_POWDER));
    }

    private InventoryClickEvent click(int rawSlot) {
        return new InventoryClickEvent(
                player.getOpenInventory(),
                InventoryType.SlotType.CONTAINER,
                rawSlot,
                ClickType.LEFT,
                InventoryAction.PICKUP_ALL);
    }
}
