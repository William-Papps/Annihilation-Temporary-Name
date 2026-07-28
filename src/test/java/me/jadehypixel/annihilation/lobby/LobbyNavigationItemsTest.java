package me.jadehypixel.annihilation.lobby;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Item;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LobbyNavigationItemsTest {
    private ServerMock server;
    private PlayerMock player;
    private LobbyNavigationItems navigation;
    private LobbyItemProtectionListener protection;
    private AtomicInteger browserOpens;
    private AtomicInteger customOpens;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        player = server.addPlayer();
        NamespacedKey protectedKey =
                new NamespacedKey(plugin, "lobby_item");
        browserOpens = new AtomicInteger();
        customOpens = new AtomicInteger();
        navigation = new LobbyNavigationItems(
                protectedKey,
                new NamespacedKey(plugin, "lobby_navigation_action"),
                ignored -> browserOpens.incrementAndGet(),
                ignored -> customOpens.incrementAndGet());
        protection = new LobbyItemProtectionListener(protectedKey);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void givesTaggedMainLobbyItemsInTheirStableSlots() {
        navigation.give(player);

        ItemStack selector = player.getInventory().getItem(
                LobbyNavigationItems.GAME_SELECTOR_SLOT);
        ItemStack creator = player.getInventory().getItem(
                LobbyNavigationItems.CUSTOM_GAME_SLOT);
        assertEquals(Material.NETHER_STAR, selector.getType());
        assertEquals(Material.BLAZE_ROD, creator.getType());
        assertEquals(
                LobbyNavigationItems.Action.GAME_SELECTOR,
                navigation.identify(selector).orElseThrow());
        assertEquals(
                LobbyNavigationItems.Action.CUSTOM_GAME,
                navigation.identify(creator).orElseThrow());
        assertTrue(protection.protectedItem(selector));
        assertTrue(protection.protectedItem(creator));
    }

    @Test
    void routesOnlyAuthenticallyTaggedItems() {
        navigation.give(player);

        assertTrue(navigation.activate(player, player.getInventory().getItem(4)));
        assertTrue(navigation.activate(player, player.getInventory().getItem(6)));
        assertFalse(navigation.activate(
                player, new ItemStack(Material.NETHER_STAR)));
        assertEquals(1, browserOpens.get());
        assertEquals(1, customOpens.get());
    }

    @Test
    void protectedItemsCannotBeDropped() {
        navigation.give(player);
        Item dropped = player.getWorld().dropItem(
                player.getLocation(),
                player.getInventory().getItem(4).clone());
        PlayerDropItemEvent event = new PlayerDropItemEvent(player, dropped);

        protection.onDrop(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void protectedItemsCannotBeCollectedByDoubleClick() {
        navigation.give(player);

        assertTrue(protection.containsProtectedItem(
                player.getInventory().getContents()));
    }
}
