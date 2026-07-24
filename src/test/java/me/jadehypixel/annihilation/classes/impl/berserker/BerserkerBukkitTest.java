package me.jadehypixel.annihilation.classes.impl.berserker;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Arrow;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BerserkerBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock berserkerPlayer;
    private PlayerMock enemy;
    private BerserkerClass berserker;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final Map<UUID, Double> armorValues = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        berserkerPlayer = addPlayer("BerserkerTester", 0.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 2.0D, TeamId.BLUE);
        berserker = new BerserkerClass(
                player -> armorValues.getOrDefault(player.getUniqueId(), 0.0D));
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(berserker);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0,
                        Set.of(OfficialClassIds.BERSERKER),
                        Set.of(),
                        false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)),
                (attacker, target, damage) -> {
                });
        framework.players().select(
                berserkerPlayer.getUniqueId(), OfficialClassIds.BERSERKER);
        framework.players().activateSelected(berserkerPlayer.getUniqueId());
        framework.loadouts().apply(
                berserkerPlayer, berserker.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTaggedStoneSwordAndWillWithoutPotionOrShovel() {
        assertEquals(Material.STONE_SWORD, berserkerPlayer.getInventory().getItem(0).getType());
        assertEquals(Material.NETHERITE_INGOT, berserkerPlayer.getInventory().getItem(3).getType());
        assertEquals(BerserkerClass.UNBREAKABLE_WILL, framework.itemTagger()
                .identify(berserkerPlayer.getInventory().getItem(3)).orElseThrow());
        assertFalse(berserkerPlayer.getInventory().contains(Material.WOODEN_SHOVEL));
        assertFalse(berserkerPlayer.getInventory().contains(Material.POTION));
        assertEquals(20.0D, berserkerPlayer.getAttribute(Attribute.MAX_HEALTH).getValue());
    }

    @Test
    void scalesFinalDamageByTheOfficialCappedArmorDifference() {
        armorValues.put(berserkerPlayer.getUniqueId(), 0.0D);
        armorValues.put(enemy.getUniqueId(), 20.0D);
        EntityDamageByEntityEvent advantaged = melee(berserkerPlayer, enemy, 10.0D);

        server.getPluginManager().callEvent(advantaged);

        assertEquals(11.0D, advantaged.getFinalDamage(), 0.000_001D);

        armorValues.put(berserkerPlayer.getUniqueId(), 20.0D);
        armorValues.put(enemy.getUniqueId(), 0.0D);
        EntityDamageByEntityEvent noAdvantage = melee(berserkerPlayer, enemy, 10.0D);
        server.getPluginManager().callEvent(noAdvantage);
        assertEquals(10.0D, noAdvantage.getFinalDamage(), 0.000_001D);

        armorValues.put(berserkerPlayer.getUniqueId(), 0.0D);
        armorValues.put(enemy.getUniqueId(), 20.0D);
        Arrow arrow = world.spawn(berserkerPlayer.getEyeLocation(), Arrow.class);
        arrow.setShooter(berserkerPlayer);
        EntityDamageByEntityEvent projectile = projectile(arrow, enemy, 10.0D);
        server.getPluginManager().callEvent(projectile);
        assertEquals(11.0D, projectile.getFinalDamage(), 0.000_001D);
    }

    @Test
    void killsGrowMaximumWithoutHealingAndLastFiveRequireMelee() {
        berserkerPlayer.setHealth(8.0D);
        awardFiveUniqueMeleeKills();
        assertEquals(30, berserker.storedMaximumHealth(berserkerPlayer.getUniqueId()));
        assertEquals(30.0D, berserkerPlayer.getAttribute(Attribute.MAX_HEALTH).getValue());
        assertEquals(8.0D, berserkerPlayer.getHealth());

        PlayerMock projectileVictim = addPlayer("ProjectileVictim", 3.0D, TeamId.BLUE);
        Arrow arrow = world.spawn(berserkerPlayer.getEyeLocation(), Arrow.class);
        arrow.setShooter(berserkerPlayer);
        callDeath(projectileVictim, berserkerPlayer, projectile(arrow, projectileVictim, 5.0D));
        assertEquals(30, berserker.storedMaximumHealth(berserkerPlayer.getUniqueId()));

        PlayerMock meleeVictim = addPlayer("MeleeVictim", 4.0D, TeamId.BLUE);
        callDeath(meleeVictim, berserkerPlayer, melee(berserkerPlayer, meleeVictim, 5.0D));
        assertEquals(31, berserker.storedMaximumHealth(berserkerPlayer.getUniqueId()));
    }

    @Test
    void progressionSurvivesClassChangeAndDeathOnAnotherClassRemovesFiveHearts() {
        awardFiveUniqueMeleeKills();
        berserkerPlayer.setHealth(25.0D);

        framework.players().activate(
                berserkerPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);

        assertEquals(30, berserker.storedMaximumHealth(berserkerPlayer.getUniqueId()));
        assertEquals(20.0D, berserkerPlayer.getAttribute(Attribute.MAX_HEALTH).getValue());
        assertEquals(20.0D, berserkerPlayer.getHealth());

        callDeath(berserkerPlayer, enemy, melee(enemy, berserkerPlayer, 5.0D));
        assertEquals(20, berserker.storedMaximumHealth(berserkerPlayer.getUniqueId()));
    }

    @Test
    void freshSpawnVictimsDoNotAwardHearts() {
        framework.freshSpawns().recordSpawn(enemy.getUniqueId());

        callDeath(enemy, berserkerPlayer, melee(berserkerPlayer, enemy, 5.0D));

        assertEquals(20, berserker.storedMaximumHealth(berserkerPlayer.getUniqueId()));
    }

    private void awardFiveUniqueMeleeKills() {
        callDeath(enemy, berserkerPlayer, melee(berserkerPlayer, enemy, 5.0D));
        for (int index = 1; index < 5; index++) {
            PlayerMock victim = addPlayer("HeartVictim" + index, 2.0D + index, TeamId.BLUE);
            callDeath(victim, berserkerPlayer, melee(berserkerPlayer, victim, 5.0D));
        }
    }

    @Test
    void willBlocksNativeKnockbackAndListedStatusEffects() {
        berserkerPlayer.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 200, 1));

        PlayerInteractEvent interaction = activateWill();

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertEquals(Event.Result.DENY, interaction.useInteractedBlock());
        assertFalse(berserkerPlayer.hasPotionEffect(PotionEffectType.SLOWNESS));
        PotionEffect speed = berserkerPlayer.getPotionEffect(PotionEffectType.SPEED);
        assertNotNull(speed);
        assertEquals(0, speed.getAmplifier());
        assertTrue(speed.getDuration() >= 400);
        assertTrue(framework.movementStatuses().isMovementImmune(
                berserkerPlayer.getUniqueId()));

        EntityKnockbackEvent knockback = new EntityKnockbackEvent(
                berserkerPlayer,
                EntityKnockbackEvent.Cause.ENTITY_ATTACK,
                new Vector(1.0D, 0.2D, 0.0D));
        server.getPluginManager().callEvent(knockback);
        assertTrue(knockback.isCancelled());

        EntityPotionEffectEvent nausea = new EntityPotionEffectEvent(
                berserkerPlayer,
                null,
                new PotionEffect(PotionEffectType.NAUSEA, 100, 0),
                EntityPotionEffectEvent.Cause.POTION_SPLASH,
                EntityPotionEffectEvent.Action.ADDED,
                false);
        server.getPluginManager().callEvent(nausea);
        assertTrue(nausea.isCancelled());
    }

    @Test
    void classChangeEndsWillButRetainsCooldownUntilRoundEnd() {
        activateWill();

        framework.players().activate(
                berserkerPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);

        assertFalse(framework.movementStatuses().isMovementImmune(
                berserkerPlayer.getUniqueId()));
        assertFalse(berserkerPlayer.hasPotionEffect(PotionEffectType.SPEED));
        assertEquals(1, framework.cooldowns().activeCount());

        framework.endRound();
        assertEquals(0, framework.cooldowns().activeCount());
        assertEquals(20, berserker.storedMaximumHealth(berserkerPlayer.getUniqueId()));
    }

    @Test
    void willImmunityEndsNaturallyAfterTwentySeconds() {
        activateWill();

        server.getScheduler().performTicks(400L);

        assertFalse(framework.movementStatuses().isMovementImmune(
                berserkerPlayer.getUniqueId()));
        assertEquals(1, framework.cooldowns().activeCount());
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private PlayerInteractEvent activateWill() {
        PlayerInteractEvent event = new PlayerInteractEvent(
                berserkerPlayer,
                Action.RIGHT_CLICK_AIR,
                berserkerPlayer.getInventory().getItem(3),
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    @SuppressWarnings("removal")
    private void callDeath(
            PlayerMock victim,
            PlayerMock killer,
            EntityDamageByEntityEvent lastDamage
    ) {
        victim.setKiller(killer);
        victim.setLastDamageCause(lastDamage);
        server.getPluginManager().callEvent(new PlayerDeathEvent(
                victim,
                lastDamage.getDamageSource(),
                new ArrayList<>(),
                0,
                Component.empty(),
                false));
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
    private EntityDamageByEntityEvent projectile(Arrow arrow, PlayerMock target, double amount) {
        return new EntityDamageByEntityEvent(
                arrow,
                target,
                EntityDamageEvent.DamageCause.PROJECTILE,
                DamageSource.builder(DamageType.ARROW)
                        .withCausingEntity(berserkerPlayer)
                        .withDirectEntity(arrow)
                        .build(),
                amount);
    }
}
