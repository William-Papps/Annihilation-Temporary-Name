package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostedLobbyProtectionListenerTest {
    private ServerMock server;
    private GameInstance game;
    private HostedLobbyProtectionListener protection;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        var world = server.addSimpleWorld("hosted-world");
        player = server.addPlayer();
        player.teleport(new Location(world, 0.5D, 65.0D, 0.5D));
        GameInstanceManager games = new GameInstanceManager();
        game = games.register(GameInstance.builder(GameCategory.HOSTED)
                .displayId("hosted-test")
                .mapTemplateId("siege-1v1")
                .worldId(world.getName())
                .hostId(UUID.randomUUID())
                .visibility(GameVisibility.PUBLIC)
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .lifecycle(GameLifecycleState.LOBBY)
                .build());
        protection = new HostedLobbyProtectionListener(games);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void blocksWorldMutationWhileHostedInstanceIsInLobby() {
        var block = player.getWorld().getBlockAt(0, 64, 0);
        block.setType(Material.STONE);
        BlockBreakEvent breaking = new BlockBreakEvent(block, player);
        BlockPlaceEvent placing = new BlockPlaceEvent(
                block,
                block.getState(),
                block,
                new ItemStack(Material.STONE),
                player,
                true,
                EquipmentSlot.HAND);

        protection.onBreak(breaking);
        protection.onPlace(placing);

        assertTrue(breaking.isCancelled());
        assertTrue(placing.isCancelled());
    }

    @Test
    void stopsOwningWorldAfterLobbyLifecycleEnds() {
        game.transitionTo(
                GameLifecycleState.ENDING,
                java.time.Instant.now());
        var block = player.getWorld().getBlockAt(0, 64, 0);
        BlockBreakEvent breaking = new BlockBreakEvent(block, player);

        protection.onBreak(breaking);

        assertFalse(breaking.isCancelled());
    }
}
