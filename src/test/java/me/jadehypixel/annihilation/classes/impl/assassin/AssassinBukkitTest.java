package me.jadehypixel.annihilation.classes.impl.assassin;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Arrow;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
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

class AssassinBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock assassinPlayer;
    private PlayerMock enemy;
    private AssassinClass assassin;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        assassinPlayer = addPlayer("AssassinTester", 0.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 3.0D, TeamId.BLUE);
        assassinPlayer.setRotation(-90.0F, 0.0F);

        assassin = new AssassinClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(assassin);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0,
                        Set.of(OfficialClassIds.ASSASSIN),
                        Set.of(),
                        false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)),
                (attacker, target, damage) -> {
                });
        framework.players().select(
                assassinPlayer.getUniqueId(), OfficialClassIds.ASSASSIN);
        framework.players().activateSelected(assassinPlayer.getUniqueId());
        framework.loadouts().apply(
                assassinPlayer, assassin.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTaggedLeapWithTheCompleteCommonLoadout() {
        ItemStack leap = assassinPlayer.getInventory().getItem(4);

        assertEquals(Material.FEATHER, leap.getType());
        assertEquals(AssassinClass.LEAP,
                framework.itemTagger().identify(leap).orElseThrow());
        assertEquals(Material.WOODEN_SHOVEL,
                assassinPlayer.getInventory().getItem(3).getType());
        assertEquals(Material.AIR,
                assassinPlayer.getInventory().getItemInOffHand().getType());
    }

    @Test
    void leapLaunchesAndConcealsEquipmentWithoutMovingInventoryForSixSeconds() {
        PlayerInteractEvent interaction = activateLeap();

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertEquals(Event.Result.DENY, interaction.useInteractedBlock());
        assertEquals(new Vector(2.1D, 0.65D, 0.0D), assassinPlayer.getVelocity());
        assertEquals(Material.LEATHER_HELMET, assassinPlayer.getInventory().getHelmet().getType());
        assertEquals(Material.LEATHER_CHESTPLATE, assassinPlayer.getInventory().getChestplate().getType());
        assertTrue(assassinPlayer.getInventory().getItemInOffHand().isEmpty());
        PotionEffect speed = assassinPlayer.getPotionEffect(PotionEffectType.SPEED);
        PotionEffect invisibility = assassinPlayer.getPotionEffect(PotionEffectType.INVISIBILITY);
        assertNotNull(speed);
        assertNotNull(invisibility);
        assertEquals(0, speed.getAmplifier());
        assertFalse(speed.hasParticles());
        assertFalse(invisibility.hasParticles());
        assertTrue(assassin.isLeaping(assassinPlayer.getUniqueId()));
        assertEquals(1, framework.cooldowns().activeCount());
    }

    @Test
    void arrowsAndFallsAreImmuneButSuccessfulMeleeRevealsWithoutInventoryMutation() {
        activateLeap();
        Arrow arrow = world.spawn(enemy.getEyeLocation(), Arrow.class);
        arrow.setShooter(enemy);
        EntityDamageByEntityEvent arrowDamage = projectile(arrow, assassinPlayer, 7.0D);

        server.getPluginManager().callEvent(arrowDamage);

        assertTrue(arrowDamage.isCancelled());
        assertTrue(assassinPlayer.hasPotionEffect(PotionEffectType.INVISIBILITY));

        EntityDamageEvent fall = new EntityDamageEvent(
                assassinPlayer,
                EntityDamageEvent.DamageCause.FALL,
                DamageSource.builder(DamageType.FALL).build(),
                12.0D);
        server.getPluginManager().callEvent(fall);
        assertTrue(fall.isCancelled());
        assertTrue(assassinPlayer.hasPotionEffect(PotionEffectType.INVISIBILITY));

        EntityDamageByEntityEvent melee = melee(enemy, assassinPlayer, 4.0D);
        server.getPluginManager().callEvent(melee);
        assertFalse(melee.isCancelled());
        assertFalse(assassinPlayer.hasPotionEffect(PotionEffectType.INVISIBILITY));
        assertEquals(Material.LEATHER_CHESTPLATE,
                assassinPlayer.getInventory().getChestplate().getType());
        assertTrue(assassinPlayer.getInventory().getItemInOffHand().isEmpty());
        assertTrue(assassinPlayer.hasPotionEffect(PotionEffectType.SPEED));
    }

    @Test
    void naturalEndRestoresEquipmentAndLeavesTheCooldownRunning() {
        activateLeap();

        server.getScheduler().performTicks(120L);

        assertFalse(assassin.isLeaping(assassinPlayer.getUniqueId()));
        assertEquals(Material.LEATHER_HELMET,
                assassinPlayer.getInventory().getHelmet().getType());
        assertEquals(Material.LEATHER_CHESTPLATE,
                assassinPlayer.getInventory().getChestplate().getType());
        assertEquals(Material.AIR,
                assassinPlayer.getInventory().getItemInOffHand().getType());
        assertFalse(assassinPlayer.hasPotionEffect(PotionEffectType.SPEED));
        assertFalse(assassinPlayer.hasPotionEffect(PotionEffectType.INVISIBILITY));
        assertEquals(1, framework.cooldowns().activeCount());
    }

    @Test
    void equipmentChangedDuringLeapIsNeverDeletedOrOverwritten() {
        activateLeap();
        assassinPlayer.getInventory().setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
        server.getScheduler().performTicks(1L);
        assertEquals(Material.IRON_CHESTPLATE,
                assassinPlayer.getInventory().getChestplate().getType());
        assassinPlayer.getInventory().setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));

        server.getScheduler().performTicks(119L);

        assertEquals(Material.DIAMOND_CHESTPLATE,
                assassinPlayer.getInventory().getChestplate().getType());
        assertFalse(assassinPlayer.getInventory().contains(Material.IRON_CHESTPLATE));
        assertFalse(assassinPlayer.getInventory().contains(Material.LEATHER_CHESTPLATE));
    }

    @Test
    void deathDoesNotSynthesizeConcealedDropsOrDropSoulboundGear() {
        activateLeap();
        assassinPlayer.getInventory().setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
        server.getScheduler().performTicks(1L);

        PlayerDeathEvent death = deathEvent(
                assassinPlayer, enemy, melee(enemy, assassinPlayer, 8.0D));
        server.getPluginManager().callEvent(death);

        assertFalse(assassin.isLeaping(assassinPlayer.getUniqueId()));
        assertEquals(Material.IRON_CHESTPLATE,
                assassinPlayer.getInventory().getChestplate().getType());
        assertTrue(death.getDrops().isEmpty());
        assertFalse(death.getDrops().stream().anyMatch(item ->
                item.getType() == Material.LEATHER_HELMET
                        || item.getType() == Material.LEATHER_CHESTPLATE
                        || item.getType() == Material.AIR));
    }

    @Test
    void classChangeRestoresEquipmentWhileRoundEndClearsTheCooldown() {
        activateLeap();

        framework.players().activate(
                assassinPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);

        assertFalse(assassin.isLeaping(assassinPlayer.getUniqueId()));
        assertEquals(Material.LEATHER_CHESTPLATE,
                assassinPlayer.getInventory().getChestplate().getType());
        assertEquals(Material.AIR,
                assassinPlayer.getInventory().getItemInOffHand().getType());
        assertEquals(1, framework.cooldowns().activeCount());

        framework.endRound();
        assertEquals(0, framework.cooldowns().activeCount());
    }

    @Test
    void enemyKillReducesAnActiveLeapCooldownByEightSeconds() {
        activateLeap();
        CooldownKey key = new CooldownKey(
                OfficialClassIds.ASSASSIN,
                "leap",
                CooldownScope.PLAYER,
                assassinPlayer.getUniqueId().toString());
        Duration before = framework.cooldowns().remaining(key);

        server.getPluginManager().callEvent(deathEvent(
                enemy, assassinPlayer, melee(assassinPlayer, enemy, 8.0D)));

        Duration after = framework.cooldowns().remaining(key);
        assertTrue(after.compareTo(before.minusSeconds(7)) < 0);
        assertTrue(after.compareTo(Duration.ofSeconds(32)) <= 0);
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private PlayerInteractEvent activateLeap() {
        PlayerInteractEvent event = new PlayerInteractEvent(
                assassinPlayer,
                Action.RIGHT_CLICK_AIR,
                assassinPlayer.getInventory().getItem(4),
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    @SuppressWarnings("removal")
    private PlayerDeathEvent deathEvent(
            PlayerMock victim,
            PlayerMock killer,
            EntityDamageByEntityEvent lastDamage
    ) {
        victim.setKiller(killer);
        victim.setLastDamageCause(lastDamage);
        return new PlayerDeathEvent(
                victim,
                lastDamage.getDamageSource(),
                new ArrayList<>(),
                0,
                Component.empty(),
                false);
    }

    @SuppressWarnings("removal")
    private EntityDamageByEntityEvent melee(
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

    @SuppressWarnings("removal")
    private EntityDamageByEntityEvent projectile(
            Arrow arrow,
            PlayerMock target,
            double amount
    ) {
        return new EntityDamageByEntityEvent(
                arrow,
                target,
                EntityDamageEvent.DamageCause.PROJECTILE,
                DamageSource.builder(DamageType.ARROW)
                        .withCausingEntity(enemy)
                        .withDirectEntity(arrow)
                        .build(),
                amount);
    }
}
