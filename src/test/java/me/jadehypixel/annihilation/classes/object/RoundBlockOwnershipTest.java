package me.jadehypixel.annihilation.classes.object;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.ExplosionResult;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.entity.ArmorStand;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoundBlockOwnershipTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock red;
    private PlayerMock blue;
    private RoundBlockOwnership ownership;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        red = server.addPlayer("RedBuilder");
        blue = server.addPlayer("BlueBuilder");
        teams.put(red.getUniqueId(), TeamId.RED);
        teams.put(blue.getUniqueId(), TeamId.BLUE);
        ownership = new RoundBlockOwnership(id -> Optional.ofNullable(teams.get(id)));
        server.getPluginManager().registerEvents(ownership, plugin);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void distinguishesNaturalFriendlyAndEnemyBlocksAtTheInclusiveRadius() {
        place(red, 2, Material.RED_WOOL);
        Block enemy = place(blue, 5, Material.BLUE_WOOL);
        world.getBlockAt(3, 64, 0).setType(Material.STONE, false);

        List<Block> targets = ownership.enemyBlocksWithin(
                new Location(world, 0.5D, 64.5D, 0.5D), TeamId.RED, 5.0D);

        assertEquals(List.of(enemy), targets);
        assertEquals(Optional.of(TeamId.RED), ownership.teamAt(world.getBlockAt(2, 64, 0)));
        assertEquals(Optional.of(TeamId.BLUE), ownership.teamAt(enemy));
        assertEquals(Optional.empty(), ownership.teamAt(world.getBlockAt(3, 64, 0)));
    }

    @Test
    void cancelledExplosionRetainsOwnershipAndSuccessfulExplosionRemovesIt() {
        Block enemy = place(blue, 1, Material.BLUE_WOOL);
        ArmorStand source = world.spawn(new Location(world, 0.5D, 65.0D, 0.5D), ArmorStand.class);
        EntityExplodeEvent cancelled = new EntityExplodeEvent(
                source,
                source.getLocation(),
                new ArrayList<>(List.of(enemy)),
                0.0F,
                ExplosionResult.DESTROY);
        cancelled.setCancelled(true);
        server.getPluginManager().callEvent(cancelled);
        assertEquals(1, ownership.size());

        EntityExplodeEvent successful = new EntityExplodeEvent(
                source,
                source.getLocation(),
                new ArrayList<>(List.of(enemy)),
                0.0F,
                ExplosionResult.DESTROY);
        server.getPluginManager().callEvent(successful);
        assertEquals(0, ownership.size());
    }

    private Block place(PlayerMock player, int x, Material material) {
        Block block = world.getBlockAt(x, 64, 0);
        BlockState replaced = block.getState();
        block.setType(material, false);
        BlockPlaceEvent event = new BlockPlaceEvent(
                block,
                replaced,
                block.getRelative(BlockFace.DOWN),
                new ItemStack(material),
                player,
                true,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return block;
    }
}
