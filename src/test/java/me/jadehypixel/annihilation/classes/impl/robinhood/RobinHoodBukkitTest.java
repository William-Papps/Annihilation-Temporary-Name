package me.jadehypixel.annihilation.classes.impl.robinhood;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.movement.MovementStatusService;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.region.RegionService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Horse;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RobinHoodBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock owner;
    private PlayerMock ally;
    private PlayerMock enemy;
    private RobinHoodClass robinHood;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        owner = addPlayer("RobinTester", 0.0D, TeamId.RED);
        ally = addPlayer("Ally", 3.0D, TeamId.RED);
        enemy = addPlayer("Enemy", 6.0D, TeamId.BLUE);
        robinHood = new RobinHoodClass(type -> type == PotionEffectType.POISON);
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(robinHood);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.ROBIN_HOOD), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                NexusHealthService.empty(),
                MovementStatusService.none(),
                RegionService.unrestricted());
        framework.players().select(owner.getUniqueId(), OfficialClassIds.ROBIN_HOOD);
        framework.players().activateSelected(owner.getUniqueId());
        framework.loadouts().apply(owner, robinHood.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void loadoutAndSteedUsePublishedHealthAndJumpWithIsolatedFastSpeed() {
        assertEquals(Material.LEATHER_HORSE_ARMOR, owner.getInventory().getItem(4).getType());
        assertEquals(Material.PAPER, owner.getInventory().getItem(5).getType());

        PlayerInteractEvent interaction = interact(4);
        Horse horse = robinHood.activeSteed(owner.getUniqueId()).orElseThrow();

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertEquals(20.0D, horse.getAttribute(Attribute.MAX_HEALTH).getBaseValue());
        assertEquals(20.0D, horse.getHealth());
        assertEquals(0.20D,
                horse.getAttribute(Attribute.MOVEMENT_SPEED).getBaseValue(), 0.000_001D);
        assertEquals(0.8D, horse.getJumpStrength(), 0.000_001D);
        assertTrue(horse.isTamed());
        assertEquals(owner, horse.getOwner());
        assertNotNull(horse.getInventory().getSaddle());
    }

    @Test
    void steedCanBeDismissedImmediatelyWithoutDeathCooldownAndRetainsHealth() {
        interact(4);
        Horse first = robinHood.activeSteed(owner.getUniqueId()).orElseThrow();
        first.setHealth(11.0D);

        interact(4);
        assertTrue(robinHood.activeSteed(owner.getUniqueId()).isEmpty());
        assertEquals(11.0D, robinHood.retainedSteedHealth(owner.getUniqueId()));
        assertTrue(robinHood.steedDeathCooldownRemaining(owner.getUniqueId()).isZero());

        interact(4);
        Horse second = robinHood.activeSteed(owner.getUniqueId()).orElseThrow();
        assertEquals(11.0D, second.getHealth());
    }

    @Test
    void onlyEnemyPlayersAndTheirProjectilesMayDamageTheSteed() {
        interact(4);
        Horse horse = robinHood.activeSteed(owner.getUniqueId()).orElseThrow();

        EntityDamageEvent fall = new EntityDamageEvent(
                horse,
                EntityDamageEvent.DamageCause.FALL,
                DamageSource.builder(DamageType.FALL).build(),
                4.0D);
        server.getPluginManager().callEvent(fall);
        assertTrue(fall.isCancelled());

        EntityDamageByEntityEvent friendly = damageByEntity(
                ally,
                horse,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                attackSource(ally, ally, DamageType.PLAYER_ATTACK),
                4.0D);
        server.getPluginManager().callEvent(friendly);
        assertTrue(friendly.isCancelled());

        EntityDamageByEntityEvent hostile = damageByEntity(
                enemy,
                horse,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                attackSource(enemy, enemy, DamageType.PLAYER_ATTACK),
                4.0D);
        server.getPluginManager().callEvent(hostile);
        assertFalse(hostile.isCancelled());

        Arrow arrow = world.spawn(enemy.getLocation(), Arrow.class);
        arrow.setShooter(enemy);
        EntityDamageByEntityEvent projectile = damageByEntity(
                arrow,
                horse,
                EntityDamageEvent.DamageCause.PROJECTILE,
                attackSource(enemy, arrow, DamageType.ARROW),
                4.0D);
        server.getPluginManager().callEvent(projectile);
        assertFalse(projectile.isCancelled());

        EntityCombustByEntityEvent combust = new EntityCombustByEntityEvent(
                arrow, horse, 5.0F);
        server.getPluginManager().callEvent(combust);
        assertFalse(combust.isCancelled());
        EntityDamageEvent enemyFire = new EntityDamageEvent(
                horse,
                EntityDamageEvent.DamageCause.FIRE_TICK,
                DamageSource.builder(DamageType.ON_FIRE).build(),
                1.0D);
        server.getPluginManager().callEvent(enemyFire);
        assertFalse(enemyFire.isCancelled());
    }

    @Test
    void onlyTheSummoningRobinHoodMayMountTheSteed() {
        interact(4);
        Horse horse = robinHood.activeSteed(owner.getUniqueId()).orElseThrow();

        VehicleEnterEvent ownerMount = new VehicleEnterEvent(horse, owner);
        server.getPluginManager().callEvent(ownerMount);
        assertFalse(ownerMount.isCancelled());

        VehicleEnterEvent allyMount = new VehicleEnterEvent(horse, ally);
        server.getPluginManager().callEvent(allyMount);
        assertTrue(allyMount.isCancelled());

        VehicleEnterEvent enemyMount = new VehicleEnterEvent(horse, enemy);
        server.getPluginManager().callEvent(enemyMount);
        assertTrue(enemyMount.isCancelled());
    }

    @Test
    void enemyHitDismountsOwnerAndTemporarilyRejectsRemount() {
        interact(4);
        Horse horse = robinHood.activeSteed(owner.getUniqueId()).orElseThrow();
        horse.addPassenger(owner);
        assertTrue(horse.getPassengers().contains(owner));

        EntityDamageByEntityEvent hostile = damageByEntity(
                enemy,
                horse,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                attackSource(enemy, enemy, DamageType.PLAYER_ATTACK),
                4.0D);
        server.getPluginManager().callEvent(hostile);

        assertTrue(horse.getPassengers().isEmpty());
        VehicleEnterEvent immediateRemount = new VehicleEnterEvent(horse, owner);
        server.getPluginManager().callEvent(immediateRemount);
        assertTrue(immediateRemount.isCancelled());
    }

    @Test
    void steedRejectsHarmfulPotionEffectsButAllowsBeneficialOnes() {
        interact(4);
        Horse horse = robinHood.activeSteed(owner.getUniqueId()).orElseThrow();

        EntityPotionEffectEvent harmful = potionEvent(
                horse, new PotionEffect(PotionEffectType.POISON, 100, 0));
        server.getPluginManager().callEvent(harmful);
        assertTrue(harmful.isCancelled());

        EntityPotionEffectEvent beneficial = potionEvent(
                horse, new PotionEffect(PotionEffectType.SPEED, 100, 0));
        server.getPluginManager().callEvent(beneficial);
        assertFalse(beneficial.isCancelled());
    }

    @Test
    void actualSteedDeathResetsHealthAndStartsEightySecondLockout() {
        interact(4);
        Horse horse = robinHood.activeSteed(owner.getUniqueId()).orElseThrow();
        ArrayList<ItemStack> drops = new ArrayList<>();
        drops.add(new ItemStack(Material.SADDLE));
        DamageSource source = DamageSource.builder(DamageType.PLAYER_ATTACK)
                .withCausingEntity(enemy)
                .withDirectEntity(enemy)
                .build();
        EntityDeathEvent death = new EntityDeathEvent(horse, source, drops);

        server.getPluginManager().callEvent(death);
        horse.remove();

        assertTrue(death.getDrops().isEmpty());
        assertTrue(robinHood.activeSteed(owner.getUniqueId()).isEmpty());
        assertEquals(20.0D, robinHood.retainedSteedHealth(owner.getUniqueId()));
        Duration remaining = robinHood.steedDeathCooldownRemaining(owner.getUniqueId());
        assertTrue(remaining.compareTo(Duration.ofSeconds(79)) > 0);
        assertTrue(remaining.compareTo(Duration.ofSeconds(80)) <= 0);
        interact(4);
        assertTrue(robinHood.activeSteed(owner.getUniqueId()).isEmpty());
    }

    @Test
    void aerialAgilityIsCancellableWhileItsThirtySecondCooldownContinues() {
        PlayerInteractEvent activation = interact(5);
        PotionEffect slowFalling = owner.getPotionEffect(PotionEffectType.SLOW_FALLING);

        assertEquals(Event.Result.DENY, activation.useItemInHand());
        assertNotNull(slowFalling);
        assertEquals(200, slowFalling.getDuration());
        assertEquals(0, slowFalling.getAmplifier());
        assertTrue(robinHood.aerialAgilityActive(owner.getUniqueId()));

        interact(5);

        assertNull(owner.getPotionEffect(PotionEffectType.SLOW_FALLING));
        assertFalse(robinHood.aerialAgilityActive(owner.getUniqueId()));
        Duration remaining = robinHood.aerialAgilityCooldownRemaining(owner.getUniqueId());
        assertTrue(remaining.compareTo(Duration.ofSeconds(29)) > 0);
        assertTrue(remaining.compareTo(Duration.ofSeconds(30)) <= 0);
        interact(5);
        assertFalse(robinHood.aerialAgilityActive(owner.getUniqueId()));
    }

    @Test
    void classChangeDespawnsSteedPreservesItsHealthAndEndsAerialAgility() {
        interact(4);
        Horse horse = robinHood.activeSteed(owner.getUniqueId()).orElseThrow();
        horse.setHealth(9.0D);
        interact(5);

        framework.players().activate(owner.getUniqueId(), OfficialClassIds.CIVILIAN);

        assertTrue(robinHood.activeSteed(owner.getUniqueId()).isEmpty());
        assertEquals(9.0D, robinHood.retainedSteedHealth(owner.getUniqueId()));
        assertFalse(robinHood.aerialAgilityActive(owner.getUniqueId()));
        assertNull(owner.getPotionEffect(PotionEffectType.SLOW_FALLING));
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private PlayerInteractEvent interact(int slot) {
        owner.getInventory().setHeldItemSlot(slot);
        ItemStack item = owner.getInventory().getItemInMainHand();
        PlayerInteractEvent event = new PlayerInteractEvent(
                owner,
                Action.RIGHT_CLICK_AIR,
                item,
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private static EntityPotionEffectEvent potionEvent(Horse horse, PotionEffect effect) {
        return new EntityPotionEffectEvent(
                horse,
                null,
                effect,
                EntityPotionEffectEvent.Cause.POTION_SPLASH,
                EntityPotionEffectEvent.Action.ADDED,
                false);
    }

    private static DamageSource attackSource(
            org.bukkit.entity.Entity causing,
            org.bukkit.entity.Entity direct,
            DamageType type
    ) {
        return DamageSource.builder(type)
                .withCausingEntity(causing)
                .withDirectEntity(direct)
                .build();
    }

    @SuppressWarnings("removal")
    private static EntityDamageByEntityEvent damageByEntity(
            org.bukkit.entity.Entity damager,
            org.bukkit.entity.Entity target,
            EntityDamageEvent.DamageCause cause,
            DamageSource source,
            double damage
    ) {
        return new EntityDamageByEntityEvent(damager, target, cause, source, damage);
    }
}
