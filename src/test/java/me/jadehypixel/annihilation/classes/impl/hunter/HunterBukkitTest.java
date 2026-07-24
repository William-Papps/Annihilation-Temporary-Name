package me.jadehypixel.annihilation.classes.impl.hunter;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.combat.DamageKind;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.support.RecordingCombatService;
import me.jadehypixel.annihilation.team.TeamId;
import me.jadehypixel.annihilation.visibility.PrivateGlowingSession;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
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

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HunterBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock hunterPlayer;
    private PlayerMock ally;
    private PlayerMock enemy;
    private PlayerMock farEnemy;
    private HunterClass hunter;
    private ClassFramework framework;
    private RecordingCombatService combat;
    private RecordingGlowPresenter glowing;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final Map<UUID, UUID> missileTargets = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        plugin.getConfig().set("classes.hunter.traps.cooldown-seconds", 0);
        world = server.addSimpleWorld("world");
        fillGround(-5, 25, -5, 25);
        hunterPlayer = addPlayer("HunterTester", 0.5D, 65.0D, 0.5D, TeamId.RED);
        ally = addPlayer("AllyTester", 2.5D, 65.0D, 0.5D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 3.5D, 65.0D, 0.5D, TeamId.BLUE);
        farEnemy = addPlayer("FarEnemyTester", 15.5D, 65.0D, 0.5D, TeamId.BLUE);
        glowing = new RecordingGlowPresenter();

        hunter = new HunterClass(
                (owner, target) -> {
                    Snowball projectile = world.spawn(owner.getEyeLocation(), Snowball.class);
                    projectile.setShooter(owner);
                    missileTargets.put(projectile.getUniqueId(), target.getUniqueId());
                    return projectile;
                },
                (owner, block) -> false,
                glowing);
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(hunter);
        registry.freeze();
        combat = new RecordingCombatService();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0, Set.of(OfficialClassIds.HUNTER), Set.of(), false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)),
                combat);
        framework.players().select(hunterPlayer.getUniqueId(), OfficialClassIds.HUNTER);
        framework.players().activateSelected(hunterPlayer.getUniqueId());
        framework.loadouts().apply(hunterPlayer, hunter.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTheCurrentLeadAndShulkerShellStarterLoadout() {
        ItemStack trapSnare = hunterPlayer.getInventory().getItem(4);
        ItemStack flurry = hunterPlayer.getInventory().getItem(5);

        assertEquals(Material.LEAD, trapSnare.getType());
        assertEquals(HunterClass.TRAP_SNARE,
                framework.itemTagger().identify(trapSnare).orElseThrow());
        assertEquals(Material.SHULKER_SHELL, flurry.getType());
        assertEquals(HunterClass.FLURRY,
                framework.itemTagger().identify(flurry).orElseThrow());
        assertEquals(Material.WOODEN_SHOVEL, hunterPlayer.getInventory().getItem(3).getType());
    }

    @Test
    void trapSelectionCyclesAndAFlatSurfaceCreatesTheMaximumThreeByThreeTrap() {
        assertEquals(HunterTrapType.FREEZE,
                hunter.selectedTrap(hunterPlayer.getUniqueId()));
        PlayerInteractEvent selection = interact(4, Action.RIGHT_CLICK_AIR, null);

        assertEquals(Event.Result.DENY, selection.useItemInHand());
        assertEquals(HunterTrapType.BLAST,
                hunter.selectedTrap(hunterPlayer.getUniqueId()));
        interact(4, Action.LEFT_CLICK_BLOCK, world.getBlockAt(10, 64, 10));

        assertEquals(1, hunter.trapCount());
        assertEquals(9, hunter.occupiedTrapBlockCount());
    }

    @Test
    void freezeTrapIgnoresTeammatesThenSlowsTheFirstEnemyForTenSeconds() {
        Block center = world.getBlockAt(10, 64, 10);
        interact(4, Action.LEFT_CLICK_BLOCK, center);

        stepOn(ally, center);
        assertEquals(1, hunter.trapCount());
        assertNull(ally.getPotionEffect(PotionEffectType.SLOWNESS));

        assertTrue(hunter.isTrapBlock(center));
        stepOn(enemy, center);
        assertEquals(0, hunter.trapCount());
        PotionEffect slowness = enemy.getPotionEffect(PotionEffectType.SLOWNESS);
        assertNotNull(slowness);
        assertEquals(1, slowness.getAmplifier());
        assertEquals(200, slowness.getDuration());
    }

    @Test
    void blastDecayAndLevitationUseTheirCurrentDamageAndEffectTaxonomy() {
        cycleTo(HunterTrapType.BLAST);
        Block blast = world.getBlockAt(8, 64, 8);
        interact(4, Action.LEFT_CLICK_BLOCK, blast);
        stepOn(enemy, blast);

        assertEquals(1, combat.hits().size());
        assertEquals(4.0D, combat.hits().getFirst().damage().amount());
        assertEquals(DamageKind.EXPLOSION, combat.hits().getFirst().damage().kind());
        assertTrue(enemy.getVelocity().lengthSquared() > 0.0D);

        cycleTo(HunterTrapType.DECAY);
        Block decay = world.getBlockAt(12, 64, 8);
        interact(4, Action.LEFT_CLICK_BLOCK, decay);
        stepOn(enemy, decay);
        PotionEffect wither = enemy.getPotionEffect(PotionEffectType.WITHER);
        assertNotNull(wither);
        assertEquals(1, wither.getAmplifier());
        assertEquals(160, wither.getDuration());

        cycleTo(HunterTrapType.LEVITATION);
        Block levitation = world.getBlockAt(16, 64, 8);
        interact(4, Action.LEFT_CLICK_BLOCK, levitation);
        stepOn(enemy, levitation);
        assertEquals(0, enemy.getPotionEffect(PotionEffectType.LEVITATION).getAmplifier());
        assertEquals(160, enemy.getPotionEffect(PotionEffectType.LEVITATION).getDuration());
        assertEquals(0, enemy.getPotionEffect(PotionEffectType.SLOWNESS).getAmplifier());
    }

    @Test
    void replacingOneTrapTypeMovesItAndClassExitDestroysEveryOwnedTrap() {
        interact(4, Action.LEFT_CLICK_BLOCK, world.getBlockAt(8, 64, 8));
        interact(4, Action.LEFT_CLICK_BLOCK, world.getBlockAt(16, 64, 8));

        assertEquals(1, hunter.trapCount());
        assertEquals(9, hunter.occupiedTrapBlockCount());
        framework.players().activate(hunterPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertEquals(0, hunter.trapCount());
        assertEquals(0, hunter.occupiedTrapBlockCount());
    }

    @Test
    void flurryLaunchesOneMissilePerEnemyInsideTheExactTenBlockSphere() {
        PlayerMock secondEnemy = addPlayer(
                "SecondEnemy", 4.5D, 65.0D, 0.5D, TeamId.BLUE);

        interact(5, Action.RIGHT_CLICK_AIR, null);

        assertEquals(2, hunter.missileCount());
        assertEquals(2, missileTargets.size());
        assertTrue(missileTargets.containsValue(enemy.getUniqueId()));
        assertTrue(missileTargets.containsValue(secondEnemy.getUniqueId()));
        assertFalse(missileTargets.containsValue(ally.getUniqueId()));
        assertFalse(missileTargets.containsValue(farEnemy.getUniqueId()));
    }

    @Test
    void missileHitDealsArmorReducedProjectileDamageReducesCooldownAndPrivatelyGlows() {
        interact(5, Action.RIGHT_CLICK_AIR, null);
        Snowball projectile = missileFor(enemy);
        projectile.setVelocity(new org.bukkit.util.Vector(1.0D, 0.0D, 0.0D));
        EntityDamageByEntityEvent impact = damage(
                projectile,
                enemy,
                EntityDamageEvent.DamageCause.PROJECTILE,
                DamageType.MOB_PROJECTILE,
                4.0D);

        server.getPluginManager().callEvent(impact);

        assertTrue(impact.isCancelled());
        assertEquals(0, hunter.missileCount());
        assertEquals(1, combat.hits().size());
        assertEquals(12.0D, combat.hits().getFirst().damage().amount());
        assertEquals(DamageKind.PROJECTILE, combat.hits().getFirst().damage().kind());
        assertTrue(combat.hits().getFirst().damage().awardsKillCredit());
        assertTrue(enemy.getVelocity().getX() > 0.0D);
        assertTrue(framework.cooldowns().remaining(flurryCooldown()).toMillis() <= 45_000L);
        assertTrue(framework.cooldowns().remaining(flurryCooldown()).toMillis() > 44_000L);
        assertEquals(1, hunter.glowCount());
        assertTrue(glowing.visible.contains(new GlowPair(
                hunterPlayer.getUniqueId(), enemy.getUniqueId())));

        server.getScheduler().performTicks(100L);
        assertEquals(0, hunter.glowCount());
        assertTrue(glowing.restored.contains(new GlowPair(
                hunterPlayer.getUniqueId(), enemy.getUniqueId())));
    }

    @Test
    void aPunchedMissileIsDestroyedWithoutDamageOrCooldownReduction() {
        interact(5, Action.RIGHT_CLICK_AIR, null);
        Snowball projectile = missileFor(enemy);
        EntityDamageByEntityEvent punch = damage(
                hunterPlayer,
                projectile,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageType.PLAYER_ATTACK,
                1.0D);

        server.getPluginManager().callEvent(punch);

        assertTrue(punch.isCancelled());
        assertEquals(0, hunter.missileCount());
        assertTrue(combat.hits().isEmpty());
        assertEquals(0, hunter.glowCount());
        assertTrue(framework.cooldowns().remaining(flurryCooldown()).toMillis() > 49_000L);
    }

    @Test
    void missedMissilesSelfDestructAtThePublishedTwentySeconds() {
        interact(5, Action.RIGHT_CLICK_AIR, null);
        assertEquals(1, hunter.missileCount());

        server.getScheduler().performTicks(399L);
        assertEquals(1, hunter.missileCount());
        server.getScheduler().performTicks(1L);
        assertEquals(0, hunter.missileCount());
    }

    @Test
    void emptyFlurryDoesNotConsumeItsCooldownAndRoundEndCleansLiveState() {
        enemy.teleport(new Location(world, 15.5D, 65.0D, 4.5D));
        interact(5, Action.RIGHT_CLICK_AIR, null);
        assertEquals(0, hunter.missileCount());
        assertTrue(framework.cooldowns().isReady(flurryCooldown()));

        enemy.teleport(new Location(world, 3.5D, 65.0D, 0.5D));
        interact(5, Action.RIGHT_CLICK_AIR, null);
        interact(4, Action.LEFT_CLICK_BLOCK, world.getBlockAt(10, 64, 10));
        assertEquals(1, hunter.missileCount());
        assertEquals(1, hunter.trapCount());

        framework.endRound();
        assertEquals(0, hunter.missileCount());
        assertEquals(0, hunter.trapCount());
        assertTrue(framework.cooldowns().isReady(flurryCooldown()));
    }

    private void fillGround(int minimumX, int maximumX, int minimumZ, int maximumZ) {
        for (int x = minimumX; x <= maximumX; x++) {
            for (int z = minimumZ; z <= maximumZ; z++) {
                world.getBlockAt(x, 64, z).setType(Material.STONE);
            }
        }
    }

    private PlayerMock addPlayer(String name, double x, double y, double z, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, y, z));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private PlayerInteractEvent interact(int slot, Action action, Block clicked) {
        hunterPlayer.getInventory().setHeldItemSlot(slot);
        PlayerInteractEvent event = new PlayerInteractEvent(
                hunterPlayer,
                action,
                hunterPlayer.getInventory().getItemInMainHand(),
                clicked,
                clicked == null ? BlockFace.SELF : BlockFace.UP,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private void cycleTo(HunterTrapType type) {
        int guard = 0;
        while (hunter.selectedTrap(hunterPlayer.getUniqueId()) != type && guard++ < 4) {
            interact(4, Action.RIGHT_CLICK_AIR, null);
        }
        assertEquals(type, hunter.selectedTrap(hunterPlayer.getUniqueId()));
    }

    private void stepOn(PlayerMock player, Block support) {
        Location from = player.getLocation();
        Location to = support.getLocation().clone().add(0.5D, 1.0D, 0.5D);
        server.getPluginManager().callEvent(new PlayerMoveEvent(player, from, to));
        player.teleport(to);
    }

    private Snowball missileFor(PlayerMock target) {
        return world.getEntitiesByClass(Snowball.class).stream()
                .filter(projectile -> target.getUniqueId().equals(
                        missileTargets.get(projectile.getUniqueId())))
                .findFirst()
                .orElseThrow();
    }

    private me.jadehypixel.annihilation.classes.cooldown.CooldownKey flurryCooldown() {
        return new me.jadehypixel.annihilation.classes.cooldown.CooldownKey(
                OfficialClassIds.HUNTER,
                "flurry",
                me.jadehypixel.annihilation.classes.cooldown.CooldownScope.PLAYER,
                hunterPlayer.getUniqueId().toString());
    }

    @SuppressWarnings("removal")
    private static EntityDamageByEntityEvent damage(
            org.bukkit.entity.Entity damager,
            org.bukkit.entity.Entity target,
            EntityDamageEvent.DamageCause cause,
            DamageType type,
            double amount
    ) {
        DamageSource source = DamageSource.builder(type)
                .withDirectEntity(damager)
                .withCausingEntity(damager)
                .build();
        return new EntityDamageByEntityEvent(damager, target, cause, source, amount);
    }

    private record GlowPair(UUID viewerId, UUID targetId) {
    }

    private static final class RecordingGlowPresenter
            implements PrivateGlowingSession.Presenter {
        private final Set<GlowPair> visible = new HashSet<>();
        private final Set<GlowPair> restored = new HashSet<>();

        @Override
        public void show(Player viewer, LivingEntity target, int durationTicks) {
            visible.add(new GlowPair(viewer.getUniqueId(), target.getUniqueId()));
        }

        @Override
        public void restore(Player viewer, LivingEntity target) {
            restored.add(new GlowPair(viewer.getUniqueId(), target.getUniqueId()));
        }
    }
}
