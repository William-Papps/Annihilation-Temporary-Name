package me.jadehypixel.annihilation.classes.impl.transporter;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.event.block.Action;
import org.bukkit.event.Event;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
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

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransporterBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock owner;
    private PlayerMock ally;
    private PlayerMock secondAlly;
    private PlayerMock enemy;
    private TransporterClass transporter;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        owner = addPlayer("PortalOwner", 0.0D, TeamId.RED);
        ally = addPlayer("PortalAlly", 2.0D, TeamId.RED);
        secondAlly = addPlayer("PortalAllyTwo", 4.0D, TeamId.RED);
        enemy = addPlayer("PortalEnemy", 6.0D, TeamId.BLUE);
        transporter = new TransporterClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(transporter);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.TRANSPORTER), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                NexusHealthService.empty());
        framework.players().select(owner.getUniqueId(), OfficialClassIds.TRANSPORTER);
        framework.players().activateSelected(owner.getUniqueId());
        framework.loadouts().apply(owner, transporter.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTaggedPortalMakerInCurrentCommonLoadout() {
        ItemStack maker = owner.getInventory().getItem(4);

        assertEquals(Material.QUARTZ, maker.getType());
        assertEquals(TransporterClass.PORTAL_MAKER,
                framework.itemTagger().identify(maker).orElseThrow());
        assertEquals(Material.WOODEN_SWORD,
                owner.getInventory().getItem(0).getType());
        assertEquals(Material.WOODEN_PICKAXE,
                owner.getInventory().getItem(1).getType());
    }

    @Test
    void allyTravelAwardsOwnerXpClearsFreshSpawnAndLocksWholePair() {
        Block first = placePortal(0);
        Block second = placePortal(10);
        assertEquals(Material.NETHER_QUARTZ_ORE, first.getType());
        assertEquals(Material.NETHER_QUARTZ_ORE, second.getType());
        assertTrue(transporter.hasCompletePair(owner.getUniqueId()));
        assertTrue(transporter.isProtected(first.getLocation()));
        assertTrue(transporter.isProtected(second.getLocation()));
        assertFalse(transporter.isProtected(
                first.getLocation().clone().add(1.0D, 0.0D, 0.0D)));

        ally.teleport(first.getLocation().clone().add(0.5D, 1.0D, 0.5D));
        assertEquals(first.getX(), ally.getLocation().getBlockX());
        assertEquals(first.getY() + 1, ally.getLocation().getBlockY());
        assertEquals(first.getZ(), ally.getLocation().getBlockZ());
        assertTrue(transporter.hasEndpointAtPlayer(ally));
        framework.freshSpawns().recordSpawn(ally.getUniqueId());
        assertTrue(transporter.attemptTravel(ally));

        assertEquals(10.5D, ally.getLocation().getX(), 0.001D);
        assertEquals(1, owner.getTotalExperience());
        assertFalse(framework.freshSpawns().isFresh(
                ally.getUniqueId(), Duration.ofSeconds(30)));

        secondAlly.teleport(second.getLocation().clone().add(0.5D, 1.0D, 0.5D));
        assertFalse(transporter.attemptTravel(secondAlly));
        assertEquals(10.5D, secondAlly.getLocation().getX(), 0.001D);
        assertEquals(1, owner.getTotalExperience());
        enemy.teleport(first.getLocation().clone().add(0.5D, 1.0D, 0.5D));
        assertFalse(transporter.attemptTravel(enemy));
    }

    @Test
    void incompletePairDiesButCompletedPairSurvivesDeathAndClassChange() {
        Block incomplete = placePortal(0);
        callDeath(owner);
        assertEquals(Material.STONE, incomplete.getType());
        assertEquals(0, transporter.pairCount());

        Block first = placePortal(0);
        Block second = placePortal(10);
        callDeath(owner);
        assertEquals(Material.NETHER_QUARTZ_ORE, first.getType());
        assertEquals(Material.NETHER_QUARTZ_ORE, second.getType());
        assertEquals(1, transporter.pairCount());

        framework.players().deactivate(owner.getUniqueId(), UnequipReason.CLASS_CHANGE);
        framework.players().activate(owner.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertEquals(1, transporter.pairCount());
        framework.endRound();
        assertEquals(Material.STONE, first.getType());
        assertEquals(Material.STONE, second.getType());
        assertEquals(0, transporter.pairCount());
    }

    @Test
    void teammateCannotBreakButEnemyBreakClosesAndRestoresConnection() {
        Block first = placePortal(0);
        Block second = placePortal(10);

        BlockBreakEvent friendlyBreak = new BlockBreakEvent(first, ally);
        server.getPluginManager().callEvent(friendlyBreak);
        assertTrue(friendlyBreak.isCancelled());
        assertEquals(1, transporter.pairCount());

        BlockBreakEvent enemyBreak = new BlockBreakEvent(second, enemy);
        server.getPluginManager().callEvent(enemyBreak);
        assertTrue(enemyBreak.isCancelled());
        assertEquals(Material.STONE, first.getType());
        assertEquals(Material.STONE, second.getType());
        assertEquals(0, transporter.pairCount());
    }

    @Test
    void enemyRightClickDestroysConnectionEvenWhenInteractionWasCancelled() {
        Block first = placePortal(0);
        Block second = placePortal(10);
        PlayerInteractEvent interaction = new PlayerInteractEvent(
                enemy,
                Action.RIGHT_CLICK_BLOCK,
                new ItemStack(Material.STICK),
                first,
                BlockFace.UP,
                EquipmentSlot.HAND);
        interaction.setCancelled(true);

        server.getPluginManager().callEvent(interaction);

        assertEquals(Event.Result.DENY, interaction.useInteractedBlock());
        assertEquals(Material.STONE, first.getType());
        assertEquals(Material.STONE, second.getType());
        assertEquals(0, transporter.pairCount());
    }

    @Test
    void deathLifecycleAlsoRemovesIncompleteConnection() {
        Block incomplete = placePortal(0);

        framework.players().deactivate(
                owner.getUniqueId(), UnequipReason.DEATH);

        assertEquals(Material.STONE, incomplete.getType());
        assertEquals(0, transporter.pairCount());
    }

    @Test
    void thirdPlacementCyclesOldestEndpointAndKeepsOnePair() {
        Block first = placePortal(0);
        Block second = placePortal(10);
        Block third = placePortal(20);

        assertEquals(Material.STONE, first.getType());
        assertEquals(Material.NETHER_QUARTZ_ORE, second.getType());
        assertEquals(Material.NETHER_QUARTZ_ORE, third.getType());
        assertEquals(1, transporter.pairCount());
        assertEquals(2, transporter.endpointCount());
    }

    @Test
    void resourceRegenerationClosesPairBeforeResourceReturns() {
        Block resource = target(0, Material.COBBLESTONE);
        rightClick(resource);
        Block second = placePortal(10);

        transporter.onResourceRegeneration(resource.getLocation());
        resource.setType(Material.IRON_ORE, false);

        assertEquals(Material.IRON_ORE, resource.getType());
        assertEquals(Material.STONE, second.getType());
        assertEquals(0, transporter.pairCount());
    }

    @Test
    void portalCommandNamesOwnedEndpointAndIncompletePortalBlocksKill() {
        Block first = placePortal(0);
        owner.teleport(first.getLocation().clone().add(0.5D, 1.0D, 0.5D));
        assertEquals(first.getX(), owner.getLocation().getBlockX());
        assertEquals(first.getY() + 1, owner.getLocation().getBlockY());
        assertEquals(first.getZ(), owner.getLocation().getBlockZ());
        assertTrue(transporter.hasEndpointAtPlayer(owner));

        assertTrue(framework.dispatchClassCommand(
                owner, "portal", new String[]{"Mid", "Route"}));
        assertEquals("Mid Route",
                transporter.portalNameAt(first.getLocation()).orElseThrow());
        assertTrue(framework.dispatchClassCommand(
                owner, "kill", new String[0]));

        placePortal(10);
        assertFalse(framework.dispatchClassCommand(
                owner, "kill", new String[0]));
    }

    @Test
    void rejectsSoulSandWaterAndBlockedHeadroomButAllowsSpiderVines() {
        Block soulSand = target(0, Material.SOUL_SAND);
        rightClick(soulSand);
        assertEquals(Material.SOUL_SAND, soulSand.getType());

        Block underwater = target(5, Material.STONE);
        underwater.getRelative(BlockFace.UP).setType(Material.WATER, false);
        rightClick(underwater);
        assertEquals(Material.STONE, underwater.getType());

        Block blocked = target(10, Material.STONE);
        blocked.getRelative(BlockFace.UP).setType(Material.DIRT, false);
        rightClick(blocked);
        assertEquals(Material.STONE, blocked.getType());

        Block chest = target(12, Material.CHEST);
        rightClick(chest);
        assertEquals(Material.CHEST, chest.getType());

        Block fence = target(14, Material.OAK_FENCE);
        rightClick(fence);
        assertEquals(Material.OAK_FENCE, fence.getType());

        Block vines = target(16, Material.STONE);
        vines.getRelative(BlockFace.UP).setType(Material.VINE, false);
        rightClick(vines);
        assertEquals(Material.NETHER_QUARTZ_ORE, vines.getType());
    }

    @Test
    void placingSolidCoverIsCancelledAndPairRemains() {
        Block first = placePortal(0);
        placePortal(10);
        Block cover = first.getRelative(BlockFace.UP);
        BlockState replaced = cover.getState();
        cover.setType(Material.DIRT, false);
        BlockPlaceEvent event = new BlockPlaceEvent(
                cover,
                replaced,
                first,
                new ItemStack(Material.DIRT),
                ally,
                true,
                EquipmentSlot.HAND);

        server.getPluginManager().callEvent(event);

        assertTrue(event.isCancelled());
        assertEquals(1, transporter.pairCount());
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 65.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private Block placePortal(int x) {
        Block block = target(x, Material.STONE);
        rightClick(block);
        return block;
    }

    private Block target(int x, Material material) {
        Block block = world.getBlockAt(x, 64, 3);
        block.setType(material, false);
        block.getRelative(BlockFace.UP).setType(Material.AIR, false);
        block.getRelative(BlockFace.UP, 2).setType(Material.AIR, false);
        return block;
    }

    private void rightClick(Block block) {
        ItemStack maker = owner.getInventory().getItem(4);
        PlayerInteractEvent event = new PlayerInteractEvent(
                owner,
                Action.RIGHT_CLICK_BLOCK,
                maker,
                block,
                BlockFace.UP,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        assertEquals(Event.Result.DENY, event.useInteractedBlock());
    }

    @SuppressWarnings("removal")
    private void callDeath(PlayerMock player) {
        EntityDamageEvent damage = new EntityDamageEvent(
                player, EntityDamageEvent.DamageCause.CUSTOM, 1.0D);
        server.getPluginManager().callEvent(new PlayerDeathEvent(
                player,
                damage.getDamageSource(),
                new ArrayList<>(),
                0,
                Component.empty(),
                false));
    }
}
