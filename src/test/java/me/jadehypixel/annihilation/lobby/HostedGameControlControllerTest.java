package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.hosted.HostedGameDraftService;
import me.jadehypixel.annihilation.game.hosted.HostedGameRuleService;
import me.jadehypixel.annihilation.game.hosted.HostedGameService;
import me.jadehypixel.annihilation.game.hosted.HostedGameSettings;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameTaskScope;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.game.modifier.GameModifierRegistry;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameStateChange;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameStateChangeType;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGameUiUpdateService;
import me.jadehypixel.annihilation.lobby.hostedui.HostedGuiSessionRegistry;
import me.jadehypixel.annihilation.presentation.MenuDefinition;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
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

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostedGameControlControllerTest {
    private ServerMock server;
    private PlayerMock host;
    private GameInstanceManager games;
    private HostedGameRuleService rules;
    private HostedGameUiUpdateService updates;
    private HostedGameControlController controller;
    private GameInstance game;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin(
                "AnnihilationPlugin");
        host = server.addPlayer();
        games = new GameInstanceManager();
        HostedGameSettings settings = new HostedGameSettings(
                true,
                10,
                1,
                Duration.ZERO,
                Duration.ofMinutes(5),
                GameVisibility.PUBLIC,
                Duration.ofMinutes(5),
                Duration.ofSeconds(30));
        HostedGameDraftService drafts =
                new HostedGameDraftService(
                        settings.draftExpiry(),
                        settings.defaultVisibility(),
                        id -> LobbyTestFixtures.maps()
                                .find(id).isPresent(),
                        Clock.systemUTC());
        HostedGameService hostedGames = new HostedGameService(
                settings,
                drafts,
                games,
                LobbyTestFixtures.maps(),
                new HostedGameService.Provisioning() {
                    @Override
                    public void create(GameInstance created) {
                        games.register(created);
                    }

                    @Override
                    public void destroy(UUID gameId) {
                        games.remove(gameId);
                    }
                },
                ignored -> {
                },
                (delay, action) -> new NoopTask(),
                ignored -> true,
                Clock.systemUTC(),
                75);
        rules = new HostedGameRuleService(
                games,
                LobbyTestFixtures.maps(),
                () -> settings,
                GameModifierRegistry.standard(),
                ignored -> true,
                (player, classId) -> true,
                ignored -> true,
                ignored -> HostedGameRuleService.RuntimeResult.UNAVAILABLE,
                Clock.systemUTC());
        HostedGameDraftService.Snapshot draft =
                hostedGames.beginDraft(
                        host.getUniqueId()).draft().orElseThrow();
        HostedGameDraftService.Snapshot selected =
                drafts.selectMap(
                        host.getUniqueId(),
                        draft.id(),
                        draft.revision(),
                        "siege-1v1");
        game = hostedGames.confirm(
                        host.getUniqueId(),
                        selected.id(),
                        selected.revision())
                .game().orElseThrow();
        updates = new HostedGameUiUpdateService(
                new HostedGuiSessionRegistry(),
                new ImmediateScheduler(),
                server::getPlayer,
                Clock.systemUTC(),
                Logger.getLogger("test"));
        controller = new HostedGameControlController(
                plugin,
                hostedGames,
                rules,
                LobbyTestFixtures.maps(),
                HostedGameControlControllerTest::menu,
                UUID::toString,
                () -> {
                },
                ignored -> {
                },
                updates,
                Clock.systemUTC());
    }

    @AfterEach
    void tearDown() {
        updates.close();
        MockBukkit.unmock();
    }

    @Test
    void settingsUpdateInsideTheSameRulesInventory() {
        controller.open(host, game);
        click(14, ClickType.LEFT);
        Inventory rulesInventory =
                host.getOpenInventory().getTopInventory();
        host.getInventory().setItem(0, new org.bukkit.inventory.ItemStack(
                Material.DIAMOND));
        host.setItemOnCursor(new org.bukkit.inventory.ItemStack(
                Material.GOLD_INGOT));

        click(10, ClickType.LEFT);
        assertSame(
                rulesInventory,
                host.getOpenInventory().getTopInventory());
        assertEquals(
                80,
                game.nexuses().require(
                        TeamId.RED).startingHealth());
        assertTrue(name(rulesInventory, 10)
                .contains("Nexus Health: 80"));
        assertEquals(
                Material.DIAMOND,
                host.getInventory().getItem(0).getType());
        assertEquals(
                Material.GOLD_INGOT,
                host.getItemOnCursor().getType());

        click(11, ClickType.LEFT);
        assertTrue(game.kitRules().allKitsUnlocked());
        assertEquals(Material.LIME_DYE,
                rulesInventory.getItem(11).getType());

        click(14, ClickType.LEFT);
        assertTrue(game.modifiers().contains(
                GameModifierRegistry
                        .DOUBLE_NEXUS_DAMAGE_PHASE_5.value()));
        assertEquals(
                Material.DIAMOND_PICKAXE,
                rulesInventory.getItem(14).getType());
    }

    @Test
    void startValidationTurnsGreenAfterLastBlockerChanges() {
        rules.setBanMode(
                host.getUniqueId(),
                game.id(),
                me.jadehypixel.annihilation.game.hosted
                        .KitBanMode.NONE);
        controller.open(host, game);
        Inventory controls =
                host.getOpenInventory().getTopInventory();
        assertEquals(
                Material.RED_CONCRETE,
                controls.getItem(15).getType());

        UUID blue = UUID.randomUUID();
        games.assignStagingParticipant(game.id(), blue);
        rules.assignTeam(
                host.getUniqueId(), game.id(),
                host.getUniqueId(), TeamId.RED);
        rules.assignTeam(
                host.getUniqueId(), game.id(),
                blue, TeamId.BLUE);
        updates.publish(HostedGameStateChange.game(
                game.id(),
                HostedGameStateChangeType.TEAM_CHANGED,
                game.uiRevision()));

        assertSame(
                controls,
                host.getOpenInventory().getTopInventory());
        assertEquals(
                Material.LIME_CONCRETE,
                controls.getItem(15).getType());
        assertEquals("Start Game", name(controls, 15));
    }

    @Test
    void teamScreenAssignsPlayersAndCaptainsWithoutCommands() {
        PlayerMock candidate = server.addPlayer();
        games.assignStagingParticipant(
                game.id(), candidate.getUniqueId());
        controller.open(host, game);

        click(13, ClickType.LEFT);
        Inventory teams =
                host.getOpenInventory().getTopInventory();
        int redSlot = -1;
        for (int slot = 0; slot < teams.getSize(); slot++) {
            if (teams.getItem(slot) != null
                    && teams.getItem(slot).getType()
                    == Material.RED_WOOL) {
                redSlot = slot;
                break;
            }
        }
        assertTrue(redSlot >= 0);
        click(redSlot, ClickType.LEFT);
        Inventory players =
                host.getOpenInventory().getTopInventory();
        int candidateSlot = -1;
        for (int slot = 0; slot < players.getSize(); slot++) {
            if (players.getItem(slot) != null
                    && name(players, slot).equals(
                    candidate.getUniqueId().toString())) {
                candidateSlot = slot;
                break;
            }
        }
        assertTrue(candidateSlot >= 0);

        click(candidateSlot, ClickType.RIGHT);

        assertEquals(
                TeamId.RED,
                game.teams().teamOf(candidate.getUniqueId())
                        .orElseThrow());
        assertEquals(
                candidate.getUniqueId(),
                game.kitBans().captains().get(TeamId.RED));
        assertSame(
                players,
                host.getOpenInventory().getTopInventory());
    }

    private void click(int rawSlot, ClickType clickType) {
        InventoryClickEvent event = new InventoryClickEvent(
                host.getOpenInventory(),
                InventoryType.SlotType.CONTAINER,
                rawSlot,
                clickType,
                InventoryAction.PICKUP_ALL);
        controller.onClick(event);
        assertTrue(event.isCancelled());
    }

    private static String name(Inventory inventory, int slot) {
        return PlainTextComponentSerializer.plainText().serialize(
                inventory.getItem(slot).getItemMeta().displayName());
    }

    private static MenuDefinition menu() {
        return new MenuDefinition(
                "hosted-controls",
                Component.text("Hosted Controls"),
                3,
                List.of(10, 11, 12, 13, 14, 15, 16),
                Map.of());
    }

    private static final class ImmediateScheduler
            implements HostedGameUiUpdateService.TickScheduler {
        @Override
        public void nextTick(Runnable action) {
            action.run();
        }

        @Override
        public boolean primaryThread() {
            return true;
        }
    }

    private static final class NoopTask
            implements GameTaskScope.CancellableTask {
        @Override
        public void cancel() {
        }

        @Override
        public boolean isCancelled() {
            return false;
        }
    }
}
