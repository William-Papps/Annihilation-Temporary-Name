package me.jadehypixel.annihilation.classes.impl.spy;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.nexus.NexusRepairResult;
import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpyBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock spyPlayer;
    private PlayerMock ally;
    private PlayerMock enemy;
    private SpyClass spy;
    private ClassFramework framework;
    private RecordingCloneSpawner clones;
    private final AtomicBoolean marked = new AtomicBoolean();
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final Map<TeamId, Location> nexuses = new EnumMap<>(TeamId.class);

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        plugin.getConfig().set("classes.spy.vanish.charge-seconds", 0.1D);
        plugin.getConfig().set("classes.spy.flee.duration-seconds", 0.2D);
        plugin.getConfig().set("classes.spy.flee.cooldown-seconds", 0.0D);
        plugin.getConfig().set("classes.spy.flee.clone-pulse-ticks", 1);
        world = server.addSimpleWorld("world");
        spyPlayer = addPlayer("SpyTester", 0.0D, TeamId.RED);
        ally = addPlayer("SpyAlly", 2.0D, TeamId.RED);
        enemy = addPlayer("SpyEnemy", 5.0D, TeamId.BLUE);
        nexuses.put(TeamId.RED, new Location(world, 0.0D, 64.0D, 50.0D));
        nexuses.put(TeamId.BLUE, new Location(world, 100.0D, 64.0D, 0.0D));
        clones = new RecordingCloneSpawner();
        spy = new SpyClass(playerId -> marked.get(), clones);
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(spy);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0, Set.of(OfficialClassIds.SPY), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                nexusService());
        framework.players().select(spyPlayer.getUniqueId(), OfficialClassIds.SPY);
        framework.players().activateSelected(spyPlayer.getUniqueId());
        framework.loadouts().apply(spyPlayer, spy.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesGoldenSwordFleeAndNoShovel() {
        assertEquals(Material.GOLDEN_SWORD, spyPlayer.getInventory().getItem(0).getType());
        assertEquals(Material.WOODEN_PICKAXE, spyPlayer.getInventory().getItem(1).getType());
        assertEquals(Material.WOODEN_AXE, spyPlayer.getInventory().getItem(2).getType());
        assertEquals(Material.SUGAR, spyPlayer.getInventory().getItem(3).getType());
        assertEquals(SpyClass.FLEE, framework.itemTagger().identify(
                spyPlayer.getInventory().getItem(3)).orElseThrow());
    }

    @Test
    void holdingStillChargesVanishAndThreeBlockBoundaryReveals() {
        vanish();

        assertTrue(spy.isVanished(spyPlayer.getUniqueId()));
        assertTrue(spyPlayer.hasPotionEffect(PotionEffectType.INVISIBILITY));
        assertEquals(Material.LEATHER_HELMET, spyPlayer.getInventory().getHelmet().getType());
        assertEquals(Material.AIR, spyPlayer.getInventory().getItemInOffHand().getType());

        move(spyPlayer.getLocation(), new Location(world, 3.0D, 64.0D, 0.0D));
        assertTrue(spy.isVanished(spyPlayer.getUniqueId()));
        move(new Location(world, 3.0D, 64.0D, 0.0D),
                new Location(world, 3.01D, 64.0D, 0.0D));

        assertFalse(spy.isVanished(spyPlayer.getUniqueId()));
        assertFalse(spyPlayer.hasPotionEffect(PotionEffectType.INVISIBILITY));
        assertEquals(Material.LEATHER_HELMET, spyPlayer.getInventory().getHelmet().getType());
        assertEquals(Material.AIR, spyPlayer.getInventory().getItemInOffHand().getType());
    }

    @Test
    void movementRestartsChargeAndMarkOfDeathPreventsCompletion() {
        startSneaking();
        server.getScheduler().performTicks(1L);
        move(spyPlayer.getLocation(), new Location(world, 0.25D, 64.0D, 0.0D));
        server.getScheduler().performTicks(1L);
        assertFalse(spy.isVanished(spyPlayer.getUniqueId()));
        server.getScheduler().performTicks(1L);
        assertTrue(spy.isVanished(spyPlayer.getUniqueId()));

        stopSneaking();
        marked.set(true);
        startSneaking();
        server.getScheduler().performTicks(2L);
        assertFalse(spy.isVanished(spyPlayer.getUniqueId()));
        assertFalse(spyPlayer.hasPotionEffect(PotionEffectType.INVISIBILITY));
    }

    @Test
    void backstabAddsOneRawDamageOnlyBehindCurrentEnemy() {
        enemy.teleport(new Location(world, 0.0D, 64.0D, 0.0D, 0.0F, 0.0F));
        spyPlayer.teleport(new Location(world, 0.0D, 64.0D, -2.0D));
        EntityDamageByEntityEvent behind = melee(spyPlayer, enemy, 3.0D);
        server.getPluginManager().callEvent(behind);
        assertEquals(4.0D, behind.getDamage());

        spyPlayer.teleport(new Location(world, 0.0D, 64.0D, 2.0D));
        EntityDamageByEntityEvent front = melee(spyPlayer, enemy, 3.0D);
        server.getPluginManager().callEvent(front);
        assertEquals(3.0D, front.getDamage());

        ally.teleport(new Location(world, 0.0D, 64.0D, 0.0D, 0.0F, 0.0F));
        spyPlayer.teleport(new Location(world, 0.0D, 64.0D, -2.0D));
        EntityDamageByEntityEvent friendly = melee(spyPlayer, ally, 3.0D);
        server.getPluginManager().callEvent(friendly);
        assertEquals(3.0D, friendly.getDamage());
    }

    @Test
    void fleeCopiesVisibleArmorThenConcealsAndAnimatesNonDamagingClone() {
        interactFlee();

        assertTrue(clones.armorVisibleAtSpawn);
        assertEquals(1, spy.cloneCount());
        assertEquals(1, spy.concealmentCount());
        assertTrue(spyPlayer.hasPotionEffect(PotionEffectType.INVISIBILITY));
        assertEquals(Material.LEATHER_CHESTPLATE,
                spyPlayer.getInventory().getChestplate().getType());

        server.getScheduler().performTicks(1L);
        assertTrue(clones.handle.moves > 0 || clones.handle.punches > 0);
        server.getScheduler().performTicks(3L);

        assertEquals(0, spy.cloneCount());
        assertEquals(0, spy.concealmentCount());
        assertTrue(clones.handle.removed);
        assertEquals(Material.LEATHER_CHESTPLATE,
                spyPlayer.getInventory().getChestplate().getType());
        assertFalse(spyPlayer.hasPotionEffect(PotionEffectType.INVISIBILITY));
    }

    @Test
    void fleeIsAllowedAtOwnNexusButRejectedAtEnemyNexusWithoutCooldown() {
        nexuses.put(TeamId.RED, spyPlayer.getLocation());
        interactFlee();
        assertEquals(1, clones.spawns);
        server.getScheduler().performTicks(4L);

        nexuses.put(TeamId.BLUE, spyPlayer.getLocation());
        interactFlee();
        assertEquals(1, clones.spawns);
        assertEquals(0, spy.cloneCount());
        assertEquals(0, framework.cooldowns().activeCount());
    }

    @Test
    void quitLeavesTheCurrentInventoryUntouched() {
        vanish();
        spyPlayer.getInventory().setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
        server.getScheduler().performTicks(1L);

        server.getPluginManager().callEvent(new PlayerQuitEvent(
                spyPlayer, Component.text("left"), PlayerQuitEvent.QuitReason.DISCONNECTED));

        assertEquals(Material.IRON_CHESTPLATE,
                spyPlayer.getInventory().getChestplate().getType());
        assertFalse(spyPlayer.getInventory().contains(Material.LEATHER_CHESTPLATE));
        assertEquals(0, spy.concealmentCount());
    }

    @Test
    void attackAndDeathRevealWithoutSynthesizingEquipmentDrops() {
        vanish();
        server.getPluginManager().callEvent(melee(spyPlayer, enemy, 3.0D));
        assertFalse(spy.isVanished(spyPlayer.getUniqueId()));
        assertEquals(Material.LEATHER_HELMET, spyPlayer.getInventory().getHelmet().getType());

        stopSneaking();
        startSneaking();
        server.getScheduler().performTicks(2L);
        assertTrue(spy.isVanished(spyPlayer.getUniqueId()));
        spyPlayer.getInventory().setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
        server.getScheduler().performTicks(1L);
        PlayerDeathEvent death = new PlayerDeathEvent(
                spyPlayer,
                DamageSource.builder(DamageType.GENERIC).build(),
                new ArrayList<>(),
                0,
                Component.empty(),
                false);
        server.getPluginManager().callEvent(death);
        assertEquals(Material.IRON_CHESTPLATE,
                spyPlayer.getInventory().getChestplate().getType());
        assertTrue(death.getDrops().isEmpty());
        assertFalse(death.getDrops().stream().anyMatch(item ->
                item.getType() == Material.LEATHER_HELMET
                        || item.getType() == Material.LEATHER_CHESTPLATE
                        || item.getType() == Material.AIR));
        assertEquals(0, spy.concealmentCount());
    }

    @Test
    void classExitAndRoundEndCleanAllTransientResources() {
        interactFlee();
        framework.players().activate(spyPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertEquals(0, spy.cloneCount());
        assertEquals(0, spy.concealmentCount());
        assertEquals(Material.LEATHER_BOOTS, spyPlayer.getInventory().getBoots().getType());

        framework.endRound();
        assertEquals(0, framework.cooldowns().activeCount());
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private NexusHealthService nexusService() {
        return new NexusHealthService() {
            @Override
            public NexusRepairResult repair(Player source, TeamId team, int amount) {
                return new NexusRepairResult(0, 0);
            }

            @Override
            public Optional<NexusSnapshot> snapshot(TeamId team) {
                Location location = nexuses.get(team);
                return location == null
                        ? Optional.empty()
                        : Optional.of(new NexusSnapshot(team, location, location, 75, 75));
            }
        };
    }

    private void vanish() {
        startSneaking();
        server.getScheduler().performTicks(2L);
    }

    private void startSneaking() {
        spyPlayer.setSneaking(true);
        server.getPluginManager().callEvent(new PlayerToggleSneakEvent(spyPlayer, true));
    }

    private void stopSneaking() {
        spyPlayer.setSneaking(false);
        server.getPluginManager().callEvent(new PlayerToggleSneakEvent(spyPlayer, false));
    }

    private void move(Location from, Location to) {
        server.getPluginManager().callEvent(new PlayerMoveEvent(spyPlayer, from, to));
    }

    private PlayerInteractEvent interactFlee() {
        spyPlayer.getInventory().setHeldItemSlot(3);
        PlayerInteractEvent event = new PlayerInteractEvent(
                spyPlayer,
                Action.RIGHT_CLICK_AIR,
                spyPlayer.getInventory().getItemInMainHand(),
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        assertEquals(Event.Result.DENY, event.useItemInHand());
        return event;
    }

    @SuppressWarnings("removal")
    private static EntityDamageByEntityEvent melee(
            PlayerMock attacker,
            PlayerMock target,
            double damage
    ) {
        return new EntityDamageByEntityEvent(
                attacker,
                target,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageSource.builder(DamageType.PLAYER_ATTACK)
                        .withCausingEntity(attacker)
                        .withDirectEntity(attacker)
                        .build(),
                damage);
    }

    private final class RecordingCloneSpawner implements SpyCloneSpawner {
        private int spawns;
        private boolean armorVisibleAtSpawn;
        private RecordingCloneHandle handle;

        @Override
        public CloneHandle spawn(Player source) {
            spawns++;
            armorVisibleAtSpawn = source.getInventory().getChestplate() != null;
            handle = new RecordingCloneHandle(source.getLocation());
            return handle;
        }
    }

    private static final class RecordingCloneHandle implements SpyCloneSpawner.CloneHandle {
        private Location location;
        private boolean removed;
        private int moves;
        private int punches;

        private RecordingCloneHandle(Location location) {
            this.location = location.clone();
        }

        @Override
        public boolean isValid() {
            return !removed;
        }

        @Override
        public Location location() {
            return location.clone();
        }

        @Override
        public void moveToward(Player target, double distance) {
            moves++;
            location.add(target.getLocation().toVector().subtract(location.toVector())
                    .normalize().multiply(distance));
        }

        @Override
        public void punch(Player target) {
            punches++;
        }

        @Override
        public void remove() {
            removed = true;
        }
    }
}
