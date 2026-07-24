package me.jadehypixel.annihilation.classes.impl.riftwalker;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.movement.MovementStatusService;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.nexus.NexusRepairResult;
import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.region.RegionService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiftWalkerBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock caster;
    private PlayerMock target;
    private RiftWalkerClass riftWalker;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        caster = addPlayer("RiftTester", 0.0D, TeamId.RED);
        target = addPlayer("Marker", 50.0D, TeamId.RED);
        riftWalker = new RiftWalkerClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(riftWalker);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.RIFT_WALKER), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                nexusService(),
                MovementStatusService.none(),
                location -> location.getWorld() != null && location.getWorld().equals(world));
        framework.players().select(caster.getUniqueId(), OfficialClassIds.RIFT_WALKER);
        framework.players().activateSelected(caster.getUniqueId());
        framework.loadouts().apply(caster, riftWalker.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesRiftRodAndRightClickOpensPagedDestinationMenu() {
        ItemStack rod = caster.getInventory().getItem(4);
        assertEquals(Material.BLAZE_ROD, rod.getType());
        assertEquals(RiftWalkerClass.RIFT_OPENER,
                framework.itemTagger().identify(rod).orElseThrow());

        PlayerInteractEvent event = interact(Action.RIGHT_CLICK_AIR);

        assertEquals(Event.Result.DENY, event.useItemInHand());
        assertInstanceOf(
                RiftWalkerMenuHolder.class,
                caster.getOpenInventory().getTopInventory().getHolder());
        assertTrue(java.util.Arrays.stream(
                        caster.getOpenInventory().getTopInventory().getContents())
                .anyMatch(item -> item != null && item.getType() == Material.PLAYER_HEAD));
    }

    @Test
    void tenSecondRiftMovesAtMostThreeSneakingAlliesAndAppliesWeakness() {
        PlayerMock first = addPlayer("First", 1.0D, TeamId.RED);
        PlayerMock second = addPlayer("Second", 2.0D, TeamId.RED);
        PlayerMock third = addPlayer("Third", 2.5D, TeamId.RED);
        PlayerMock fourth = addPlayer("Fourth", 2.75D, TeamId.RED);
        PlayerMock standing = addPlayer("Standing", 1.5D, TeamId.RED);
        first.setSneaking(true);
        second.setSneaking(true);
        third.setSneaking(true);
        fourth.setSneaking(true);

        assertTrue(riftWalker.startRift(
                caster, RiftDestination.player(target.getUniqueId())));
        server.getScheduler().performTicks(199L);
        assertTrue(riftWalker.hasSession(caster.getUniqueId()));
        assertEquals(0.0D, caster.getLocation().getX(), 0.000_001D);

        server.getScheduler().performTicks(1L);

        assertFalse(riftWalker.hasSession(caster.getUniqueId()));
        assertEquals(50.0D, caster.getLocation().getX(), 0.000_001D);
        assertEquals(50.0D, first.getLocation().getX(), 0.000_001D);
        assertEquals(50.0D, second.getLocation().getX(), 0.000_001D);
        assertEquals(50.0D, third.getLocation().getX(), 0.000_001D);
        assertEquals(2.75D, fourth.getLocation().getX(), 0.000_001D);
        assertEquals(1.5D, standing.getLocation().getX(), 0.000_001D);
        PotionEffect weakness = caster.getPotionEffect(PotionEffectType.WEAKNESS);
        assertNotNull(weakness);
        assertEquals(1, weakness.getAmplifier());
        assertEquals(100, weakness.getDuration());
        Duration remaining = riftWalker.cooldownRemaining(caster.getUniqueId());
        assertTrue(remaining.compareTo(Duration.ofSeconds(119)) > 0);
        assertTrue(remaining.compareTo(Duration.ofSeconds(120)) <= 0);
    }

    @Test
    void leavingTheThreeDimensionalRiftCancelsWithoutCooldown() {
        assertTrue(riftWalker.startRift(
                caster, RiftDestination.player(target.getUniqueId())));
        caster.teleport(new Location(world, 0.0D, 67.1D, 0.0D));

        server.getScheduler().performTicks(1L);

        assertFalse(riftWalker.hasSession(caster.getUniqueId()));
        assertEquals(Duration.ZERO, riftWalker.cooldownRemaining(caster.getUniqueId()));
    }

    @Test
    void leftClickAndClassChangeBothCancelWithoutCooldown() {
        assertTrue(riftWalker.startRift(
                caster, RiftDestination.player(target.getUniqueId())));
        interact(Action.LEFT_CLICK_AIR);
        assertFalse(riftWalker.hasSession(caster.getUniqueId()));
        assertEquals(Duration.ZERO, riftWalker.cooldownRemaining(caster.getUniqueId()));

        assertTrue(riftWalker.startRift(
                caster, RiftDestination.player(target.getUniqueId())));
        framework.players().activate(caster.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertFalse(riftWalker.hasSession(caster.getUniqueId()));
        assertEquals(Duration.ZERO, riftWalker.cooldownRemaining(caster.getUniqueId()));
    }

    @Test
    void invisibleAndNearNexusTargetsCannotStartAChannel() {
        target.setInvisible(true);
        assertFalse(riftWalker.startRift(
                caster, RiftDestination.player(target.getUniqueId())));
        target.setInvisible(false);
        target.teleport(new Location(world, 100.0D, 64.0D, 100.0D));

        assertFalse(riftWalker.startRift(
                caster, RiftDestination.player(target.getUniqueId())));
        assertEquals(0, riftWalker.sessionCount());
        assertEquals(Duration.ZERO, riftWalker.cooldownRemaining(caster.getUniqueId()));
    }

    @Test
    void playerTargetBecomingNexusAdjacentCancelsDuringTheCountdown() {
        assertTrue(riftWalker.startRift(
                caster, RiftDestination.player(target.getUniqueId())));
        server.getScheduler().performTicks(40L);
        target.teleport(new Location(world, 100.0D, 64.0D, 100.0D));

        server.getScheduler().performTicks(1L);

        assertFalse(riftWalker.hasSession(caster.getUniqueId()));
        assertEquals(Duration.ZERO, riftWalker.cooldownRemaining(caster.getUniqueId()));
        assertEquals(0.0D, caster.getLocation().getX(), 0.000_001D);
    }

    @Test
    void baseDestinationUsesTheConfiguredFriendlyWarpPoint() {
        assertTrue(riftWalker.startRift(
                caster, RiftDestination.base(TeamId.RED)));

        server.getScheduler().performTicks(200L);

        assertEquals(-90.0D, caster.getLocation().getX(), 0.000_001D);
        assertEquals(-90.0D, caster.getLocation().getZ(), 0.000_001D);
        Duration remaining = riftWalker.cooldownRemaining(caster.getUniqueId());
        assertTrue(remaining.compareTo(Duration.ofSeconds(29)) > 0);
        assertTrue(remaining.compareTo(Duration.ofSeconds(30)) <= 0);
    }

    @Test
    void enemyLandDestinationUsesStableGroundOutsideTheNexusArea() {
        world.getBlockAt(77, 63, 77).setType(Material.STONE, false);
        assertTrue(riftWalker.startRift(
                caster, RiftDestination.enemyLand(TeamId.BLUE)));

        server.getScheduler().performTicks(200L);

        assertEquals(77.5D, caster.getLocation().getX(), 0.000_001D);
        assertEquals(64.0D, caster.getLocation().getY(), 0.000_001D);
        assertEquals(77.5D, caster.getLocation().getZ(), 0.000_001D);
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private PlayerInteractEvent interact(Action action) {
        caster.getInventory().setHeldItemSlot(4);
        ItemStack item = caster.getInventory().getItemInMainHand();
        PlayerInteractEvent event = new PlayerInteractEvent(
                caster,
                action,
                item,
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private NexusHealthService nexusService() {
        return new NexusHealthService() {
            @Override
            public NexusRepairResult repair(
                    org.bukkit.entity.Player source,
                    TeamId team,
                    int amount
            ) {
                return new NexusRepairResult(0, 75);
            }

            @Override
            public Optional<NexusSnapshot> snapshot(TeamId team) {
                return switch (team) {
                    case RED -> Optional.of(new NexusSnapshot(
                            TeamId.RED,
                            new Location(world, -100.0D, 6.0D, -100.0D),
                            new Location(world, -90.0D, 64.0D, -90.0D),
                            75,
                            75));
                    case BLUE -> Optional.of(new NexusSnapshot(
                            TeamId.BLUE,
                            new Location(world, 100.0D, 6.0D, 100.0D),
                            new Location(world, 90.0D, 64.0D, 90.0D),
                            75,
                            75));
                    case YELLOW, GREEN -> Optional.empty();
                };
            }
        };
    }
}
