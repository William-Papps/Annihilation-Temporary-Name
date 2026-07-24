package me.jadehypixel.annihilation.classes.impl.tank;

import io.papermc.paper.event.player.PlayerStopUsingItemEvent;
import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.menu.PaperClassMenuService;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.combat.DamageKind;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.support.RecordingCombatService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Arrow;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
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

import java.time.Duration;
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

class TankBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock tankPlayer;
    private PlayerMock ally;
    private PlayerMock enemy;
    private TankClass tank;
    private ClassFramework framework;
    private RecordingCombatService combat;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final Set<UUID> blocking = new HashSet<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        tankPlayer = addPlayer("TankTester", 0.0D, 0.0D, TeamId.RED);
        ally = addPlayer("Ally", 2.0D, 0.0D, TeamId.RED);
        enemy = addPlayer("Enemy", 6.0D, 0.0D, TeamId.BLUE);
        combat = new RecordingCombatService();
        tank = new TankClass(player -> blocking.contains(player.getUniqueId()));
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(tank);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.TANK), Set.of(), false),
                NexusTargetProvider.empty(),
                new PaperClassMenuService(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                combat);
        framework.players().select(tankPlayer.getUniqueId(), OfficialClassIds.TANK);
        framework.players().activateSelected(tankPlayer.getUniqueId());
        framework.loadouts().apply(tankPlayer, tank.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void loadoutAndSwordShieldInputEnterThePublishedStance() {
        assertEquals(Material.STONE_SWORD, tankPlayer.getInventory().getItem(0).getType());
        assertEquals(Material.TURTLE_SCUTE, tankPlayer.getInventory().getItem(4).getType());
        assertEquals(Material.SHIELD,
                tankPlayer.getInventory().getItemInOffHand().getType());
        assertEquals(30.0D, tank.stamina(tankPlayer.getUniqueId()));

        blocking.add(tankPlayer.getUniqueId());
        PlayerInteractEvent event = interact(0);

        assertEquals(Event.Result.DENY, event.useInteractedBlock());
        assertTrue(tank.isDefending(tankPlayer.getUniqueId()));
    }

    @Test
    void stanceNegatesDamageButFallAndFatalServerDamageBypassIt() {
        startDefending();

        EntityDamageEvent lava = damage(
                tankPlayer, EntityDamageEvent.DamageCause.LAVA, DamageType.LAVA, 4.0D);
        server.getPluginManager().callEvent(lava);
        assertTrue(lava.isCancelled());
        assertEquals(30.0D, tank.stamina(tankPlayer.getUniqueId()));

        EntityDamageByEntityEvent friendly = damageByEntity(
                ally, tankPlayer, EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageType.PLAYER_ATTACK, 5.0D);
        server.getPluginManager().callEvent(friendly);
        assertTrue(friendly.isCancelled());
        assertEquals(30.0D, tank.stamina(tankPlayer.getUniqueId()));

        EntityDamageByEntityEvent hostile = damageByEntity(
                enemy, tankPlayer, EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageType.PLAYER_ATTACK, 5.0D);
        server.getPluginManager().callEvent(hostile);
        assertTrue(hostile.isCancelled());
        assertEquals(25.0D, tank.stamina(tankPlayer.getUniqueId()));

        EntityDamageEvent fall = damage(
                tankPlayer, EntityDamageEvent.DamageCause.FALL, DamageType.FALL, 4.0D);
        server.getPluginManager().callEvent(fall);
        assertFalse(fall.isCancelled());

        EntityDamageEvent voidDamage = damage(
                tankPlayer, EntityDamageEvent.DamageCause.VOID, DamageType.OUT_OF_WORLD, 4.0D);
        server.getPluginManager().callEvent(voidDamage);
        assertFalse(voidDamage.isCancelled());
    }

    @Test
    void depletedStaminaLocksMovementUntilOnePointRecovers() {
        startDefending();
        EntityDamageByEntityEvent lethalDrain = damageByEntity(
                enemy, tankPlayer, EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageType.PLAYER_ATTACK, 30.0D);

        server.getPluginManager().callEvent(lethalDrain);

        assertTrue(lethalDrain.isCancelled());
        assertEquals(0.0D, tank.stamina(tankPlayer.getUniqueId()));
        assertFalse(tank.isDefending(tankPlayer.getUniqueId()));
        assertTrue(tank.isExhausted(tankPlayer.getUniqueId()));
        assertTrue(framework.movementStatuses().isImmobilized(
                tankPlayer.getUniqueId()));
        assertNotNull(tankPlayer.getPotionEffect(PotionEffectType.SLOWNESS));

        blocking.remove(tankPlayer.getUniqueId());
        server.getScheduler().performTicks(19L);
        assertTrue(tank.isExhausted(tankPlayer.getUniqueId()));
        blocking.add(tankPlayer.getUniqueId());
        interact(0);
        assertFalse(tank.isDefending(tankPlayer.getUniqueId()));
        blocking.remove(tankPlayer.getUniqueId());

        server.getScheduler().performTicks(1L);
        assertEquals(1.0D, tank.stamina(tankPlayer.getUniqueId()), 0.000_001D);
        assertFalse(tank.isExhausted(tankPlayer.getUniqueId()));
        assertFalse(framework.movementStatuses().isImmobilized(
                tankPlayer.getUniqueId()));
        assertNull(tankPlayer.getPotionEffect(PotionEffectType.SLOWNESS));
    }

    @Test
    void phalanxProtectsNearbyAlliesFromArrowsAndTheirFireWithoutDrain() {
        startDefending();
        Arrow arrow = world.spawn(enemy.getLocation(), Arrow.class);
        arrow.setShooter(enemy);
        EntityDamageByEntityEvent arrowDamage = damageByEntity(
                arrow, ally, EntityDamageEvent.DamageCause.PROJECTILE,
                DamageType.ARROW, 6.0D);

        server.getPluginManager().callEvent(arrowDamage);

        assertTrue(arrowDamage.isCancelled());
        assertEquals(30.0D, tank.stamina(tankPlayer.getUniqueId()));
        EntityCombustByEntityEvent combust = new EntityCombustByEntityEvent(
                arrow, ally, 5.0F);
        server.getPluginManager().callEvent(combust);
        assertTrue(combust.isCancelled());

        ally.teleport(new Location(world, 6.0D, 64.0D, 0.0D));
        EntityDamageByEntityEvent distantDamage = damageByEntity(
                arrow, ally, EntityDamageEvent.DamageCause.PROJECTILE,
                DamageType.ARROW, 6.0D);
        server.getPluginManager().callEvent(distantDamage);
        assertFalse(distantDamage.isCancelled());
    }

    @Test
    void fiveSecondReleaseChargesOneDoubleDamageMeleeHitForFiveSeconds() {
        startDefending();
        server.getScheduler().performTicks(99L);
        stopDefending(99);
        assertFalse(tank.isDevastatingEdgeReady(tankPlayer.getUniqueId()));

        startDefending();
        server.getScheduler().performTicks(100L);
        stopDefending(100);
        assertTrue(tank.isDevastatingEdgeReady(tankPlayer.getUniqueId()));

        EntityDamageByEntityEvent empowered = damageByEntity(
                tankPlayer, enemy, EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageType.PLAYER_ATTACK, 3.0D);
        server.getPluginManager().callEvent(empowered);
        assertEquals(6.0D, empowered.getFinalDamage(), 0.000_001D);
        assertFalse(tank.isDevastatingEdgeReady(tankPlayer.getUniqueId()));

        EntityDamageByEntityEvent ordinary = damageByEntity(
                tankPlayer, enemy, EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageType.PLAYER_ATTACK, 3.0D);
        server.getPluginManager().callEvent(ordinary);
        assertEquals(3.0D, ordinary.getFinalDamage(), 0.000_001D);

        startDefending();
        server.getScheduler().performTicks(100L);
        stopDefending(100);
        server.getScheduler().performTicks(100L);
        assertFalse(tank.isDevastatingEdgeReady(tankPlayer.getUniqueId()));
    }

    @Test
    void shieldChargeHitsEachEnemyOnceMovesThemAndStartsSixtySecondCooldown() {
        enemy.teleport(new Location(world, 0.0D, 64.0D, 1.0D));
        ally.teleport(new Location(world, 0.0D, 64.0D, 0.5D));

        PlayerInteractEvent event = interact(4);

        assertEquals(Event.Result.DENY, event.useItemInHand());
        assertTrue(tank.isCharging(tankPlayer.getUniqueId()));
        assertEquals(1, combat.hits().size());
        RecordingCombatService.Hit hit = combat.hits().getFirst();
        assertEquals(tankPlayer.getUniqueId(), hit.attackerId());
        assertEquals(enemy.getUniqueId(), hit.targetId());
        assertEquals(4.0D, hit.damage().amount());
        assertEquals(DamageKind.PHYSICAL, hit.damage().kind());
        assertNotNull(enemy.getPotionEffect(PotionEffectType.NAUSEA));
        assertTrue(enemy.getVelocity().getZ() > 0.0D);
        assertEquals(0.35D, enemy.getVelocity().getY(), 0.000_001D);

        server.getScheduler().performTicks(2L);
        assertEquals(1, combat.hits().size());

        tankPlayer.teleport(new Location(world, 0.0D, 64.0D, 9.0D));
        server.getScheduler().performTicks(1L);
        assertFalse(tank.isCharging(tankPlayer.getUniqueId()));
        Duration remaining = tank.shieldChargeCooldownRemaining(
                tankPlayer.getUniqueId());
        assertTrue(remaining.compareTo(Duration.ofSeconds(59)) > 0);
        assertTrue(remaining.compareTo(Duration.ofSeconds(60)) <= 0);

        interact(4);
        assertFalse(tank.isCharging(tankPlayer.getUniqueId()));
        assertEquals(1, combat.hits().size());
    }

    @Test
    void classChangeClearsStanceExhaustionAndChargeState() {
        startDefending();
        EntityDamageByEntityEvent lethalDrain = damageByEntity(
                enemy, tankPlayer, EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageType.PLAYER_ATTACK, 30.0D);
        server.getPluginManager().callEvent(lethalDrain);
        assertTrue(tank.isExhausted(tankPlayer.getUniqueId()));

        framework.players().activate(tankPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);

        assertFalse(tank.isDefending(tankPlayer.getUniqueId()));
        assertFalse(tank.isExhausted(tankPlayer.getUniqueId()));
        assertFalse(tank.isCharging(tankPlayer.getUniqueId()));
        assertFalse(framework.movementStatuses().isImmobilized(
                tankPlayer.getUniqueId()));
        assertNull(tankPlayer.getPotionEffect(PotionEffectType.SLOWNESS));
    }

    private PlayerMock addPlayer(String name, double x, double z, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, z));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private void startDefending() {
        blocking.add(tankPlayer.getUniqueId());
        interact(0);
        assertTrue(tank.isDefending(tankPlayer.getUniqueId()));
    }

    private void stopDefending(int ticksHeld) {
        blocking.remove(tankPlayer.getUniqueId());
        server.getPluginManager().callEvent(new PlayerStopUsingItemEvent(
                tankPlayer,
                tankPlayer.getInventory().getItemInMainHand(),
                ticksHeld));
    }

    private PlayerInteractEvent interact(int slot) {
        tankPlayer.getInventory().setHeldItemSlot(slot);
        ItemStack item = tankPlayer.getInventory().getItemInMainHand();
        PlayerInteractEvent event = new PlayerInteractEvent(
                tankPlayer,
                Action.RIGHT_CLICK_AIR,
                item,
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private static EntityDamageEvent damage(
            org.bukkit.entity.Entity victim,
            EntityDamageEvent.DamageCause cause,
            DamageType type,
            double amount
    ) {
        return new EntityDamageEvent(
                victim,
                cause,
                DamageSource.builder(type).build(),
                amount);
    }

    @SuppressWarnings("removal")
    private static EntityDamageByEntityEvent damageByEntity(
            org.bukkit.entity.Entity damager,
            org.bukkit.entity.Entity victim,
            EntityDamageEvent.DamageCause cause,
            DamageType type,
            double amount
    ) {
        DamageSource source = DamageSource.builder(type)
                .withCausingEntity(damager instanceof Arrow arrow
                        && arrow.getShooter() instanceof org.bukkit.entity.Entity shooter
                        ? shooter : damager)
                .withDirectEntity(damager)
                .build();
        return new EntityDamageByEntityEvent(damager, victim, cause, source, amount);
    }
}
