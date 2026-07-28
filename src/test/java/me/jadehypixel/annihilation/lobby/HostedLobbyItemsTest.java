package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostedLobbyItemsTest {
    private ServerMock server;
    private PlayerMock host;
    private PlayerMock guest;
    private HostedLobbyItems items;
    private GameInstance game;
    private AtomicInteger controls;
    private AtomicInteger leaves;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin(
                "AnnihilationPlugin");
        host = server.addPlayer("Host");
        guest = server.addPlayer("Guest");
        controls = new AtomicInteger();
        leaves = new AtomicInteger();
        items = new HostedLobbyItems(
                new NamespacedKey(plugin, "lobby_item"),
                new NamespacedKey(plugin, "hosted_lobby_action"),
                (ignoredPlayer, ignoredGame) ->
                        controls.incrementAndGet(),
                ignored -> leaves.incrementAndGet());
        game = GameInstance.builder(GameCategory.HOSTED)
                .displayId("hosted-test")
                .mapTemplateId("siege-1v1")
                .worldId("hosted-world")
                .hostId(host.getUniqueId())
                .visibility(GameVisibility.PUBLIC)
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .build();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void givesControlsOnlyToHostButLetsEveryMemberLeave() {
        items.give(host, game);
        items.give(guest, game);

        ItemStack hostControl = host.getInventory().getItem(
                HostedLobbyItems.CONTROL_SLOT);
        ItemStack hostLeave = host.getInventory().getItem(
                HostedLobbyItems.LEAVE_SLOT);
        assertEquals(Material.BLAZE_ROD, hostControl.getType());
        assertEquals(Material.MAGMA_CREAM, hostLeave.getType());
        assertNull(guest.getInventory().getItem(
                HostedLobbyItems.CONTROL_SLOT));
        assertEquals(
                Material.MAGMA_CREAM,
                guest.getInventory().getItem(
                        HostedLobbyItems.LEAVE_SLOT).getType());

        assertTrue(items.activate(host, game, hostControl));
        assertTrue(items.activate(guest, game, guest.getInventory()
                .getItem(HostedLobbyItems.LEAVE_SLOT)));
        assertEquals(1, controls.get());
        assertEquals(1, leaves.get());
    }

    @Test
    void rejectsVisuallySimilarUntaggedItems() {
        assertFalse(items.activate(
                host, game, new ItemStack(Material.BLAZE_ROD)));
        assertEquals(0, controls.get());
    }
}
