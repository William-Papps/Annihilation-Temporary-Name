package me.jadehypixel.annihilation.classes.impl.scout;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.FishHookMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoutBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock scoutPlayer;
    private PlayerMock ally;
    private PlayerMock enemy;
    private ScoutClass scout;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final AtomicBoolean immobilized = new AtomicBoolean();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        scoutPlayer = addPlayer("ScoutTester", 0.0D, TeamId.RED);
        ally = addPlayer("AllyTester", 2.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 4.0D, TeamId.BLUE);

        plugin.getConfig().set("classes.scout.grapple.cooldown-seconds", 60);
        plugin.getConfig().set("classes.scout.grapple.combat-tag-seconds", 5);
        plugin.getConfig().set("classes.scout.grapple.durability-loss-chance", 1.0D);

        scout = new ScoutClass(ScoutBukkitTest::collisionBoxes);
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(scout);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(50_000, Set.of(), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                NexusHealthService.empty(),
                playerId -> immobilized.get() && playerId.equals(scoutPlayer.getUniqueId()));
        framework.players().select(scoutPlayer.getUniqueId(), OfficialClassIds.SCOUT);
        framework.players().activateSelected(scoutPlayer.getUniqueId());
        framework.loadouts().apply(scoutPlayer, scout.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesGoldenSwordTaggedGrappleAndPermanentSpeedOne() {
        assertEquals(Material.GOLDEN_SWORD,
                scoutPlayer.getInventory().getItem(0).getType());
        ItemStack grapple = scoutPlayer.getInventory().getItem(4);
        assertEquals(Material.FISHING_ROD, grapple.getType());
        assertEquals(ScoutClass.GRAPPLE,
                framework.itemTagger().identify(grapple).orElseThrow());
        assertFalse(scout.loadout().require(ScoutClass.GRAPPLE)
                .item().policy().abilityStatusVisible());
        assertNotNull(scoutPlayer.getPotionEffect(PotionEffectType.SPEED));
        assertEquals(0, scoutPlayer.getPotionEffect(PotionEffectType.SPEED).getAmplifier());
        assertTrue(scoutPlayer.getPotionEffect(PotionEffectType.SPEED).isInfinite());
    }

    @Test
    void taggedMainHandGrappleHalvesFinalFallDamage() {
        ItemStack grapple = scoutPlayer.getInventory().getItem(4);
        scoutPlayer.getInventory().setItemInMainHand(grapple);
        EntityDamageEvent held = new EntityDamageEvent(
                scoutPlayer,
                EntityDamageEvent.DamageCause.FALL,
                DamageSource.builder(DamageType.FALL).build(),
                10.0D);
        server.getPluginManager().callEvent(held);
        assertEquals(5.0D, held.getFinalDamage(), 0.000_001D);

        scoutPlayer.getInventory().setItemInMainHand(new ItemStack(Material.FISHING_ROD));
        EntityDamageEvent ordinary = new EntityDamageEvent(
                scoutPlayer,
                EntityDamageEvent.DamageCause.FALL,
                DamageSource.builder(DamageType.FALL).build(),
                10.0D);
        server.getPluginManager().callEvent(ordinary);
        assertEquals(10.0D, ordinary.getFinalDamage(), 0.000_001D);
    }

    @Test
    void enemyHitTagsOnlyTheScoutVictimAndPreventsGrappling() {
        equipGrapple();
        server.getPluginManager().callEvent(damage(scoutPlayer, enemy, 2.0D));
        PlayerFishEvent allowedAfterAttacking = cast(newHook(), PlayerFishEvent.State.FISHING);
        assertFalse(allowedAfterAttacking.isCancelled());
        cast((FishHookMock) allowedAfterAttacking.getHook(), PlayerFishEvent.State.FAILED_ATTEMPT);

        server.getPluginManager().callEvent(damage(ally, scoutPlayer, 2.0D));
        PlayerFishEvent allowedAfterAllyHit = cast(newHook(), PlayerFishEvent.State.FISHING);
        assertFalse(allowedAfterAllyHit.isCancelled());
        cast((FishHookMock) allowedAfterAllyHit.getHook(), PlayerFishEvent.State.FAILED_ATTEMPT);

        server.getPluginManager().callEvent(damage(enemy, scoutPlayer, 2.0D));
        FishHookMock taggedHook = newHook();
        PlayerFishEvent throwable = cast(taggedHook, PlayerFishEvent.State.FISHING);
        PlayerFishEvent blocked = cast(taggedHook, PlayerFishEvent.State.REEL_IN);

        assertFalse(throwable.isCancelled());
        assertTrue(blocked.isCancelled());
        assertEquals(1, framework.cooldowns().activeCount());
    }

    @Test
    void ordinaryFishingRodsCannotActivateGrapplePhysics() {
        scoutPlayer.getInventory().setItemInMainHand(new ItemStack(Material.FISHING_ROD));
        FishHookMock hook = newHook();

        cast(hook, PlayerFishEvent.State.FISHING);
        hook.teleport(new Location(world, 10.0D, 70.0D, 0.0D));
        cast(hook, PlayerFishEvent.State.IN_GROUND);
        cast(hook, PlayerFishEvent.State.REEL_IN);
        server.getScheduler().performTicks(1L);

        assertEquals(0.0D, scoutPlayer.getVelocity().lengthSquared(), 0.000_001D);
        assertEquals(0, framework.cooldowns().activeCount());
    }

    @Test
    @SuppressWarnings("removal")
    void activeGrappleHookCannotDamageOrPullAPlayer() {
        equipGrapple();
        FishHookMock hook = newHook();
        cast(hook, PlayerFishEvent.State.FISHING);
        EntityDamageByEntityEvent hookDamage = new EntityDamageByEntityEvent(
                hook,
                enemy,
                EntityDamageEvent.DamageCause.PROJECTILE,
                DamageSource.builder(DamageType.THROWN)
                        .withCausingEntity(scoutPlayer)
                        .withDirectEntity(hook)
                        .build(),
                1.0D);

        server.getPluginManager().callEvent(hookDamage);

        assertTrue(hookDamage.isCancelled());
    }

    @Test
    void activeGrapplePassesThroughPlayersInsteadOfHookingThem() {
        equipGrapple();
        FishHookMock hook = newHook();
        cast(hook, PlayerFishEvent.State.FISHING);

        ProjectileHitEvent hit =
                new ProjectileHitEvent(
                        hook, enemy, null, null);
        server.getPluginManager().callEvent(hit);

        assertTrue(hit.isCancelled());
        assertEquals(null, hook.getHookedEntity());
        assertTrue(hook.isValid());
    }

    @Test
    void deathImmediatelyClearsTheScoutCombatTag() {
        equipGrapple();
        server.getPluginManager().callEvent(
                damage(enemy, scoutPlayer, 2.0D));
        assertEquals(1, framework.cooldowns().activeCount());

        server.getPluginManager().callEvent(new PlayerDeathEvent(
                scoutPlayer,
                DamageSource.builder(DamageType.GENERIC).build(),
                new ArrayList<>(),
                0,
                net.kyori.adventure.text.Component.empty(),
                false));

        assertEquals(0, framework.cooldowns().activeCount());
    }

    @Test
    void statusRestrictionsPreventGrapplingButNotCastingAndOffhandRemainsBlocked() {
        equipGrapple();
        scoutPlayer.setFireTicks(20);
        FishHookMock burningHook = newHook();
        assertFalse(cast(burningHook, PlayerFishEvent.State.FISHING).isCancelled());
        assertTrue(cast(burningHook, PlayerFishEvent.State.REEL_IN).isCancelled());
        scoutPlayer.setFireTicks(0);

        immobilized.set(true);
        FishHookMock immobilizedHook = newHook();
        assertFalse(cast(immobilizedHook, PlayerFishEvent.State.FISHING).isCancelled());
        assertTrue(cast(immobilizedHook, PlayerFishEvent.State.REEL_IN).isCancelled());
        immobilized.set(false);

        ItemStack grapple = scoutPlayer.getInventory().getItemInMainHand();
        scoutPlayer.getInventory().setItemInOffHand(grapple);
        scoutPlayer.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        PlayerFishEvent offhand = fish(
                newHook(), EquipmentSlot.OFF_HAND, PlayerFishEvent.State.FISHING);
        assertTrue(offhand.isCancelled());
    }

    @Test
    void successfulTerrainPullLaunchesStartsCooldownAndUsesOfficialDurabilityRoll() {
        ItemStack grapple = equipGrapple();
        FishHookMock hook = newHook();
        cast(hook, PlayerFishEvent.State.FISHING);
        hook.teleport(new Location(world, 10.5D, 71.01D, 0.5D));
        world.getBlockAt(10, 70, 0).setType(Material.STONE);
        cast(hook, PlayerFishEvent.State.IN_GROUND);
        server.getScheduler().performTicks(1L);

        assertTrue(scoutPlayer.getVelocity().lengthSquared() > 0.0D);
        grapple = scoutPlayer.getInventory().getItemInMainHand();
        Damageable meta = (Damageable) grapple.getItemMeta();
        assertEquals(1, meta.getDamage());
        assertEquals(1, framework.cooldowns().activeCount());
        assertFalse(hook.isValid());
        assertFalse(cast(newHook(), PlayerFishEvent.State.FISHING).isCancelled());

        PlayerItemDamageEvent vanillaDamage = new PlayerItemDamageEvent(
                scoutPlayer, grapple, 1, 1);
        server.getPluginManager().callEvent(vanillaDamage);
        assertTrue(vanillaDamage.isCancelled());
    }

    @Test
    void reelInBeforeTerrainContactCannotLaunch() {
        equipGrapple();
        FishHookMock hook = newHook();
        cast(hook, PlayerFishEvent.State.FISHING);
        hook.teleport(new Location(world, 10.0D, 70.0D, 0.0D));

        cast(hook, PlayerFishEvent.State.REEL_IN);
        server.getScheduler().performTicks(1L);

        assertEquals(0.0D, scoutPlayer.getVelocity().lengthSquared(), 0.000_001D);
        assertEquals(0, framework.cooldowns().activeCount());
        assertFalse(hook.isValid());
    }

    @Test
    void serverConfirmedTopFacePullUsesCollisionContact() {
        equipGrapple();
        FishHookMock hook = newHook();
        cast(hook, PlayerFishEvent.State.FISHING);
        hook.teleport(new Location(world, 10.5D, 71.01D, 0.5D));
        world.getBlockAt(10, 70, 0).setType(Material.STONE);

        cast(hook, PlayerFishEvent.State.IN_GROUND);
        server.getScheduler().performTicks(1L);

        assertTrue(scoutPlayer.getVelocity().lengthSquared() > 0.0D);
        assertEquals(1, framework.cooldowns().activeCount());
        assertFalse(hook.isValid());
    }

    @Test
    void fullCubeSideContactCannotLaunch() {
        equipGrapple();
        FishHookMock hook = newHook();
        cast(hook, PlayerFishEvent.State.FISHING);
        hook.teleport(new Location(world, 9.99D, 70.5D, 0.5D));
        world.getBlockAt(10, 70, 0).setType(Material.STONE);

        cast(hook, PlayerFishEvent.State.IN_GROUND);

        assertEquals(0.0D, scoutPlayer.getVelocity().lengthSquared(), 0.000_001D);
        assertEquals(0, framework.cooldowns().activeCount());
        assertFalse(hook.isValid());
    }

    @Test
    void fenceSideContactCanLaunch() {
        equipGrapple();
        FishHookMock hook = newHook();
        cast(hook, PlayerFishEvent.State.FISHING);
        hook.teleport(new Location(world, 10.36D, 70.5D, 0.5D));
        world.getBlockAt(10, 70, 0).setType(Material.OAK_FENCE);

        cast(hook, PlayerFishEvent.State.IN_GROUND);

        assertTrue(scoutPlayer.getVelocity().lengthSquared() > 0.0D);
        assertEquals(1, framework.cooldowns().activeCount());
        assertFalse(hook.isValid());
    }

    @Test
    void reelInUsesSampledStationarySolidContact() {
        equipGrapple();
        FishHookMock hook = newHook();
        cast(hook, PlayerFishEvent.State.FISHING);
        hook.teleport(new Location(world, 10.0D, 70.0D, 0.0D));
        hook.setVelocity(new Vector());
        world.getBlockAt(10, 69, 0).setType(Material.STONE);
        server.getScheduler().performTicks(1L);

        cast(hook, PlayerFishEvent.State.REEL_IN);

        assertTrue(scoutPlayer.getVelocity().lengthSquared() > 0.0D);
        assertEquals(1, framework.cooldowns().activeCount());
        assertFalse(hook.isValid());
    }

    @Test
    void immediateReelAcceptsSolidContactBeforeTheHookComesToRest() {
        equipGrapple();
        FishHookMock hook = newHook();
        cast(hook, PlayerFishEvent.State.FISHING);
        hook.teleport(new Location(world, 10.0D, 70.0D, 0.0D));
        hook.setVelocity(new Vector(0.8D, 0.0D, 0.0D));
        world.getBlockAt(10, 69, 0).setType(Material.STONE);

        cast(hook, PlayerFishEvent.State.REEL_IN);

        assertTrue(scoutPlayer.getVelocity().lengthSquared() > 0.0D);
        assertEquals(1, framework.cooldowns().activeCount());
        assertFalse(hook.isValid());
    }

    @Test
    void classChangeRemovesOwnedPassiveSpeedAndRoundEndClearsTimers() {
        equipGrapple();
        server.getPluginManager().callEvent(damage(enemy, scoutPlayer, 2.0D));
        assertEquals(1, framework.cooldowns().activeCount());

        framework.players().activate(scoutPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertFalse(scoutPlayer.hasPotionEffect(PotionEffectType.SPEED));

        framework.endRound();
        assertEquals(0, framework.cooldowns().activeCount());
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private static List<BoundingBox> collisionBoxes(org.bukkit.block.Block block) {
        double x = block.getX();
        double y = block.getY();
        double z = block.getZ();
        return switch (block.getType()) {
            case STONE -> List.of(new BoundingBox(
                    x, y, z, x + 1.0D, y + 1.0D, z + 1.0D));
            case OAK_FENCE -> List.of(new BoundingBox(
                    x + 0.375D, y, z + 0.375D,
                    x + 0.625D, y + 1.5D, z + 0.625D));
            default -> List.of();
        };
    }

    private ItemStack equipGrapple() {
        ItemStack grapple = scoutPlayer.getInventory().getItem(4);
        scoutPlayer.getInventory().setItemInMainHand(grapple);
        return grapple;
    }

    private FishHookMock newHook() {
        FishHookMock hook = new FishHookMock(server, UUID.randomUUID());
        hook.setShooter(scoutPlayer);
        hook.teleport(scoutPlayer.getLocation());
        return hook;
    }

    private PlayerFishEvent cast(FishHookMock hook, PlayerFishEvent.State state) {
        return fish(hook, EquipmentSlot.HAND, state);
    }

    private PlayerFishEvent fish(
            FishHookMock hook,
            EquipmentSlot hand,
            PlayerFishEvent.State state
    ) {
        PlayerFishEvent event = new PlayerFishEvent(
                scoutPlayer, null, hook, hand, state);
        server.getPluginManager().callEvent(event);
        return event;
    }

    @SuppressWarnings("removal")
    private static EntityDamageByEntityEvent damage(
            PlayerMock attacker,
            PlayerMock target,
            double amount
    ) {
        return new EntityDamageByEntityEvent(
                attacker,
                target,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageSource.builder(DamageType.PLAYER_ATTACK)
                        .withCausingEntity(attacker)
                        .withDirectEntity(attacker)
                        .build(),
                amount);
    }
}
