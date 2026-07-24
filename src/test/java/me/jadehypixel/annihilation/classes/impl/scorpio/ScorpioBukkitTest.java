package me.jadehypixel.annihilation.classes.impl.scorpio;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.movement.MovementStatusService;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.team.TeamId;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Snowball;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.plugin.PluginDescriptionFile;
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
import java.util.concurrent.atomic.AtomicBoolean;
import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScorpioBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock caster;
    private PlayerMock enemy;
    private PlayerMock ally;
    private ScorpioClass scorpio;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final Set<UUID> immobilized = new HashSet<>();
    private final Set<UUID> movementImmune = new HashSet<>();
    private final AtomicBoolean insidePlayableMap = new AtomicBoolean(true);

    @BeforeEach
    void setUp() throws Exception {
        server = MockBukkit.mock();
        PluginDescriptionFile description = new PluginDescriptionFile(new StringReader("""
                name: AnnihilationPlugin
                version: '0.1.0-test'
                main: org.mockbukkit.mockbukkit.plugin.PluginMock
                api-version: '1.21'
                authors: [Test]
                """));
        plugin = MockBukkit.loadWith(PluginMock.class, description);
        world = server.addSimpleWorld("world");
        caster = addPlayer("ScorpioTester", 0.5D, 64.0D, 0.5D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 0.5D, 64.0D, 10.5D, TeamId.BLUE);
        ally = addPlayer("AllyTester", 4.5D, 72.0D, 0.5D, TeamId.RED);
        caster.setRotation(0.0F, 20.0F);

        scorpio = new ScorpioClass(
                ScorpioLandingValidator.paper(),
                player -> {
                    Snowball projectile = world.spawn(player.getEyeLocation(), Snowball.class);
                    projectile.setShooter(player);
                    return projectile;
                });
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(scorpio);
        registry.freeze();
        MovementStatusService statuses = new MovementStatusService() {
            @Override
            public boolean isImmobilized(UUID playerId) {
                return immobilized.contains(playerId);
            }

            @Override
            public boolean isMovementImmune(UUID playerId) {
                return movementImmune.contains(playerId);
            }
        };
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000,
                        Set.of(OfficialClassIds.SCORPIO),
                        Set.of(),
                        false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                NexusHealthService.empty(),
                statuses,
                ignored -> insidePlayableMap.get());
        activateScorpio();
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesStoneSwordTaggedNetherStarAndCompleteCommonLoadout() {
        assertEquals(Material.STONE_SWORD, caster.getInventory().getItem(0).getType());
        ItemStack hook = caster.getInventory().getItem(4);
        assertEquals(Material.NETHER_STAR, hook.getType());
        assertEquals(ScorpioClass.HOOK, framework.itemTagger().identify(hook).orElseThrow());
        assertEquals(Material.WOODEN_SHOVEL, caster.getInventory().getItem(3).getType());
        assertEquals(Material.AIR, caster.getInventory().getItemInOffHand().getType());
    }

    @Test
    void enemyHookUsesCurrentCasterPositionFacesAwayAndProtectsExactlyTenSeconds() {
        ThrownHook thrown = throwHook(Action.RIGHT_CLICK_AIR);

        assertEquals(Event.Result.DENY, thrown.interaction().useItemInHand());
        assertEquals(Material.NETHER_STAR, thrown.projectile().getItem().getType());
        assertFalse(framework.cooldowns().isReady(hookCooldown()));
        hit(thrown.projectile(), enemy);

        assertEquals(10.5D, enemy.getLocation().getZ(), 1.0E-9D);
        server.getScheduler().performTicks(5L);
        assertEquals(10.5D, enemy.getLocation().getZ(), 1.0E-9D);
        server.getScheduler().performTicks(1L);

        assertEquals(0.5D, enemy.getLocation().getX(), 1.0E-9D);
        assertEquals(1.0D, enemy.getLocation().getZ(), 1.0E-9D);
        assertEquals(caster.getLocation().getY(), enemy.getLocation().getY(), 1.0E-9D);
        assertEquals(0.0F, enemy.getLocation().getYaw(), 1.0E-6F);
        assertEquals(0.0F, enemy.getLocation().getPitch(), 1.0E-6F);
        assertTrue(framework.fallDamageImmunities().isImmune(enemy.getUniqueId()));

        server.getScheduler().performTicks(199L);
        assertTrue(framework.fallDamageImmunities().isImmune(enemy.getUniqueId()));
        server.getScheduler().performTicks(1L);
        assertFalse(framework.fallDamageImmunities().isImmune(enemy.getUniqueId()));
    }

    @Test
    void allyHookLaunchesCasterHorizontallyAndProtectsForFiveSeconds() {
        ThrownHook thrown = throwHook(Action.LEFT_CLICK_AIR);
        hit(thrown.projectile(), ally);

        assertEquals(1.5D, caster.getVelocity().getX(), 1.0E-9D);
        assertEquals(0.0D, caster.getVelocity().getY(), 1.0E-9D);
        assertEquals(0.0D, caster.getVelocity().getZ(), 1.0E-9D);
        assertTrue(framework.fallDamageImmunities().isImmune(caster.getUniqueId()));
        server.getScheduler().performTicks(99L);
        assertTrue(framework.fallDamageImmunities().isImmune(caster.getUniqueId()));
        server.getScheduler().performTicks(1L);
        assertFalse(framework.fallDamageImmunities().isImmune(caster.getUniqueId()));
    }

    @Test
    void clickModePassesThroughTheWrongRelationshipAndAcceptsTheRightOne() {
        Snowball enemyHook = throwHook(Action.RIGHT_CLICK_AIR).projectile();
        ProjectileHitEvent enemyAgainstAlly =
                new ProjectileHitEvent(enemyHook, ally, null, null);
        server.getPluginManager().callEvent(enemyAgainstAlly);
        assertTrue(enemyAgainstAlly.isCancelled());
        assertTrue(enemyHook.isValid());

        ProjectileHitEvent enemyAgainstEnemy =
                new ProjectileHitEvent(enemyHook, enemy, null, null);
        server.getPluginManager().callEvent(enemyAgainstEnemy);
        assertFalse(enemyAgainstEnemy.isCancelled());

        clearHookCooldown();
        Snowball allyHook = throwHook(Action.LEFT_CLICK_AIR).projectile();
        ProjectileHitEvent allyAgainstEnemy =
                new ProjectileHitEvent(allyHook, enemy, null, null);
        server.getPluginManager().callEvent(allyAgainstEnemy);
        assertTrue(allyAgainstEnemy.isCancelled());
        assertTrue(allyHook.isValid());

        ProjectileHitEvent allyAgainstAlly =
                new ProjectileHitEvent(allyHook, ally, null, null);
        server.getPluginManager().callEvent(allyAgainstAlly);
        assertFalse(allyAgainstAlly.isCancelled());
    }

    @Test
    void unsafeLandingBorderAndMovementImmunityRejectEnemyPulls() {
        world.getBlockAt(0, 65, 1).setType(Material.STONE);
        Snowball blocked = throwHook(Action.RIGHT_CLICK_AIR).projectile();
        hit(blocked, enemy);
        assertEquals(10.5D, enemy.getLocation().getZ(), 1.0E-9D);
        assertFalse(framework.fallDamageImmunities().isImmune(enemy.getUniqueId()));

        world.getBlockAt(0, 65, 1).setType(Material.AIR);
        clearHookCooldown();
        insidePlayableMap.set(false);
        hit(throwHook(Action.RIGHT_CLICK_AIR).projectile(), enemy);
        assertEquals(10.5D, enemy.getLocation().getZ(), 1.0E-9D);

        clearHookCooldown();
        insidePlayableMap.set(true);
        movementImmune.add(enemy.getUniqueId());
        hit(throwHook(Action.RIGHT_CLICK_AIR).projectile(), enemy);
        assertEquals(10.5D, enemy.getLocation().getZ(), 1.0E-9D);
    }

    @Test
    void aBlockBehindTheCasterDoesNotCancelAnOtherwiseSafeHook() {
        world.getBlockAt(0, 64, -1).setType(Material.STONE);

        hitEnemyAndWait(throwHook(Action.RIGHT_CLICK_AIR).projectile());

        assertEquals(1.0D, enemy.getLocation().getZ(), 1.0E-9D);
    }

    @Test
    void fourthConsecutiveEnemyReceivesWeaknessOneForTwoSeconds() {
        for (int hook = 1; hook <= 4; hook++) {
            clearHookCooldown();
            hitEnemyAndWait(throwHook(Action.RIGHT_CLICK_AIR).projectile());
            if (hook < 4) {
                assertNull(enemy.getPotionEffect(PotionEffectType.WEAKNESS));
            }
        }

        PotionEffect weakness = enemy.getPotionEffect(PotionEffectType.WEAKNESS);
        assertNotNull(weakness);
        assertEquals(0, weakness.getAmplifier());
        assertTrue(weakness.getDuration() >= 40);
    }

    @Test
    void missedEnemyHookResetsTheConsecutiveSuccesses() {
        for (int hook = 0; hook < 3; hook++) {
            clearHookCooldown();
            hitEnemyAndWait(throwHook(Action.RIGHT_CLICK_AIR).projectile());
        }
        clearHookCooldown();
        miss(throwHook(Action.RIGHT_CLICK_AIR).projectile());

        for (int hook = 0; hook < 3; hook++) {
            clearHookCooldown();
            hitEnemyAndWait(throwHook(Action.RIGHT_CLICK_AIR).projectile());
        }

        assertNull(enemy.getPotionEffect(PotionEffectType.WEAKNESS));
        clearHookCooldown();
        hitEnemyAndWait(throwHook(Action.RIGHT_CLICK_AIR).projectile());
        assertNotNull(enemy.getPotionEffect(PotionEffectType.WEAKNESS));
    }

    @Test
    void allyHookDoesNotResetEnemyHookProgress() {
        for (int hook = 0; hook < 3; hook++) {
            clearHookCooldown();
            hitEnemyAndWait(throwHook(Action.RIGHT_CLICK_AIR).projectile());
        }
        clearHookCooldown();
        hit(throwHook(Action.LEFT_CLICK_AIR).projectile(), ally);

        clearHookCooldown();
        hitEnemyAndWait(throwHook(Action.RIGHT_CLICK_AIR).projectile());

        assertNotNull(enemy.getPotionEffect(PotionEffectType.WEAKNESS));
    }

    @Test
    void unclaimedHookExpiresAfterExactlyThreeSeconds() {
        Snowball hook = throwHook(Action.RIGHT_CLICK_AIR).projectile();

        server.getScheduler().performTicks(59L);
        assertTrue(hook.isValid());
        server.getScheduler().performTicks(1L);

        assertFalse(hook.isValid());
    }

    @Test
    void cancelledTeleportCountsAsAFailedHookAndCreatesNoProtection() {
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onTeleport(PlayerTeleportEvent event) {
                if (event.getPlayer().equals(enemy)) {
                    event.setCancelled(true);
                }
            }
        }, plugin);

        hit(throwHook(Action.RIGHT_CLICK_AIR).projectile(), enemy);
        server.getScheduler().performTicks(6L);

        assertEquals(10.5D, enemy.getLocation().getZ(), 1.0E-9D);
        assertFalse(framework.fallDamageImmunities().isImmune(enemy.getUniqueId()));
        assertNull(enemy.getPotionEffect(PotionEffectType.WEAKNESS));
    }

    @Test
    void movementRestrictedCasterCannotThrowAndDoesNotConsumeCooldown() {
        immobilized.add(caster.getUniqueId());
        PlayerInteractEvent interaction = interact(Action.RIGHT_CLICK_AIR);

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertTrue(activeSnowballs().isEmpty());
        assertTrue(framework.cooldowns().isReady(hookCooldown()));
    }

    @Test
    void trackedHookDealsNoProjectileDamage() {
        Snowball hook = throwHook(Action.RIGHT_CLICK_AIR).projectile();
        EntityDamageByEntityEvent damage = projectileDamage(hook, enemy);

        server.getPluginManager().callEvent(damage);

        assertTrue(damage.isCancelled());
        miss(hook);
    }

    @Test
    void classChangeAndRoundEndCleanProjectilesCooldownsAndProtection() {
        Snowball pending = throwHook(Action.RIGHT_CLICK_AIR).projectile();
        framework.players().activate(caster.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertFalse(pending.isValid());

        framework.players().activate(caster.getUniqueId(), OfficialClassIds.SCORPIO);
        clearHookCooldown();
        framework.loadouts().apply(caster, scorpio.loadout(), Map.of(), Color.RED);
        hit(throwHook(Action.LEFT_CLICK_AIR).projectile(), ally);
        assertTrue(framework.fallDamageImmunities().isImmune(caster.getUniqueId()));

        framework.endRound();

        assertTrue(framework.cooldowns().isReady(hookCooldown()));
        assertFalse(framework.fallDamageImmunities().isImmune(caster.getUniqueId()));
    }

    private PlayerMock addPlayer(
            String name,
            double x,
            double y,
            double z,
            TeamId team
    ) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, y, z));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private void activateScorpio() {
        framework.players().select(caster.getUniqueId(), OfficialClassIds.SCORPIO);
        framework.players().activateSelected(caster.getUniqueId());
        framework.loadouts().apply(caster, scorpio.loadout(), Map.of(), Color.RED);
    }

    private ThrownHook throwHook(Action action) {
        Set<UUID> before = activeSnowballs();
        PlayerInteractEvent interaction = interact(action);
        Snowball projectile = world.getEntities().stream()
                .filter(Snowball.class::isInstance)
                .map(Snowball.class::cast)
                .filter(entity -> !before.contains(entity.getUniqueId()))
                .findFirst()
                .orElseThrow();
        return new ThrownHook(interaction, projectile);
    }

    private PlayerInteractEvent interact(Action action) {
        PlayerInteractEvent event = new PlayerInteractEvent(
                caster,
                action,
                caster.getInventory().getItem(4),
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private void hit(Snowball projectile, PlayerMock target) {
        server.getPluginManager().callEvent(
                new ProjectileHitEvent(projectile, target, null, null));
    }

    private void hitEnemyAndWait(Snowball projectile) {
        hit(projectile, enemy);
        server.getScheduler().performTicks(6L);
    }

    private void miss(Snowball projectile) {
        server.getPluginManager().callEvent(
                new ProjectileHitEvent(projectile, null, null, null));
    }

    private Set<UUID> activeSnowballs() {
        return world.getEntities().stream()
                .filter(Snowball.class::isInstance)
                .filter(Entity::isValid)
                .map(Entity::getUniqueId)
                .collect(java.util.stream.Collectors.toSet());
    }

    private void clearHookCooldown() {
        framework.cooldowns().clear(OfficialClassIds.SCORPIO);
    }

    private CooldownKey hookCooldown() {
        return new CooldownKey(
                OfficialClassIds.SCORPIO,
                "hook",
                CooldownScope.PLAYER,
                caster.getUniqueId().toString());
    }

    @SuppressWarnings("removal")
    private static EntityDamageByEntityEvent projectileDamage(
            Snowball projectile,
            PlayerMock target
    ) {
        return new EntityDamageByEntityEvent(
                projectile,
                target,
                EntityDamageEvent.DamageCause.PROJECTILE,
                1.0D);
    }

    private record ThrownHook(PlayerInteractEvent interaction, Snowball projectile) {
    }
}
