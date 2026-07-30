package me.jadehypixel.annihilation.classes.impl.immobilizer;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.impl.assassin.AssassinClass;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.movement.MovementImmunityService;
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

class ImmobilizerBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock immobilizerPlayer;
    private PlayerMock enemy;
    private PlayerMock ally;
    private PlayerMock outsideEnemy;
    private ImmobilizerClass immobilizer;
    private AssassinClass assassin;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final Map<UUID, Double> armorPoints = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        immobilizerPlayer = addPlayer("ImmobilizerTester", 0.0D, 0.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 3.0D, 0.0D, TeamId.BLUE);
        ally = addPlayer("AllyTester", 2.0D, 1.0D, TeamId.RED);
        outsideEnemy = addPlayer("OutsideEnemy", 8.0D, 0.0D, TeamId.BLUE);
        immobilizerPlayer.setRotation(-90.0F, 0.0F);

        immobilizer = new ImmobilizerClass(
                player -> armorPoints.getOrDefault(player.getUniqueId(), 0.0D),
                ImmobilizerTargetResolver.forwardCone());
        assassin = new AssassinClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(immobilizer)
                .register(assassin);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0,
                        Set.of(OfficialClassIds.IMMOBILIZER, OfficialClassIds.ASSASSIN),
                        Set.of(),
                        false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)),
                (attacker, target, damage) -> {
                });
        framework.players().select(
                immobilizerPlayer.getUniqueId(), OfficialClassIds.IMMOBILIZER);
        framework.players().activateSelected(immobilizerPlayer.getUniqueId());
        framework.loadouts().apply(
                immobilizerPlayer, immobilizer.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTaggedSlimeballWithTheCompleteCommonLoadout() {
        ItemStack item = immobilizerPlayer.getInventory().getItem(4);

        assertEquals(Material.SLIME_BALL, item.getType());
        assertEquals(ImmobilizerClass.IMMOBILIZER,
                framework.itemTagger().identify(item).orElseThrow());
        assertEquals(Material.WOODEN_SHOVEL,
                immobilizerPlayer.getInventory().getItem(3).getType());
        assertEquals(Material.AIR,
                immobilizerPlayer.getInventory().getItemInOffHand().getType());
    }

    @Test
    void rightClickAppliesTheCurrentTwoSecondUnarmoredHold() {
        PlayerInteractEvent interaction = use(Action.RIGHT_CLICK_AIR);

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertEquals(Event.Result.DENY, interaction.useInteractedBlock());
        assertTrue(immobilizer.isHolding(immobilizerPlayer.getUniqueId()));
        assertTrue(framework.movementStatuses().isImmobilized(
                immobilizerPlayer.getUniqueId()));
        assertTrue(framework.movementStatuses().isImmobilized(enemy.getUniqueId()));
        assertEffect(immobilizerPlayer, PotionEffectType.SLOWNESS, 10, 40);
        assertEffect(immobilizerPlayer, PotionEffectType.JUMP_BOOST, 128, 40);
        assertNull(immobilizerPlayer.getPotionEffect(PotionEffectType.MINING_FATIGUE));
        assertNull(immobilizerPlayer.getPotionEffect(PotionEffectType.ABSORPTION));
        assertEffect(enemy, PotionEffectType.SLOWNESS, 10, 40);
        assertEffect(enemy, PotionEffectType.JUMP_BOOST, 128, 40);
        assertEffect(enemy, PotionEffectType.MINING_FATIGUE, 1, 40);
        assertEffect(enemy, PotionEffectType.ABSORPTION, 1, 40);
        PlayerJumpEvent jump = new PlayerJumpEvent(
                enemy,
                enemy.getLocation(),
                enemy.getLocation().add(0.0D, 0.42D, 0.0D));
        server.getPluginManager().callEvent(jump);
        assertTrue(jump.isCancelled());
        assertEquals(1, framework.cooldowns().activeCount());
    }

    @Test
    void fullArmorHoldsForSixSecondsThenStartsFifteenSecondVictimImmunity() {
        armorPoints.put(enemy.getUniqueId(), 20.0D);
        use(Action.RIGHT_CLICK_AIR);

        server.getScheduler().performTicks(119L);
        assertTrue(framework.movementStatuses().isImmobilized(enemy.getUniqueId()));

        server.getScheduler().performTicks(1L);
        assertFalse(framework.movementStatuses().isImmobilized(enemy.getUniqueId()));
        assertFalse(immobilizer.isHolding(enemy.getUniqueId()));
        Duration immunity = framework.cooldowns().remaining(victimImmunityKey());
        assertTrue(immunity.compareTo(Duration.ofSeconds(14)) > 0);
        assertTrue(immunity.compareTo(Duration.ofSeconds(15)) <= 0);
        assertEquals(2, framework.cooldowns().activeCount());
    }

    @Test
    void heldPlayersCannotAttackAndIgnoreFallsButIncomingDamageDoesNotRelease() {
        use(Action.RIGHT_CLICK_AIR);

        EntityDamageByEntityEvent casterAttack = melee(immobilizerPlayer, enemy, 4.0D);
        server.getPluginManager().callEvent(casterAttack);
        assertTrue(casterAttack.isCancelled());

        EntityDamageByEntityEvent targetAttack = melee(enemy, ally, 4.0D);
        server.getPluginManager().callEvent(targetAttack);
        assertTrue(targetAttack.isCancelled());

        Arrow arrow = world.spawn(enemy.getEyeLocation(), Arrow.class);
        arrow.setShooter(enemy);
        EntityDamageByEntityEvent arrowAttack = projectile(arrow, ally, 4.0D);
        server.getPluginManager().callEvent(arrowAttack);
        assertTrue(arrowAttack.isCancelled());

        EntityDamageByEntityEvent incoming = melee(ally, enemy, 4.0D);
        server.getPluginManager().callEvent(incoming);
        assertFalse(incoming.isCancelled());
        assertTrue(immobilizer.isHolding(enemy.getUniqueId()));

        EntityDamageEvent casterFall = fall(immobilizerPlayer);
        EntityDamageEvent targetFall = fall(enemy);
        server.getPluginManager().callEvent(casterFall);
        server.getPluginManager().callEvent(targetFall);
        assertTrue(casterFall.isCancelled());
        assertTrue(targetFall.isCancelled());
    }

    @Test
    void victimImmunityPreventsASecondCasterUseWithoutConsumingCooldown() {
        use(Action.RIGHT_CLICK_AIR);
        server.getScheduler().performTicks(60L);
        framework.cooldowns().reset(abilityCooldownKey());

        use(Action.RIGHT_CLICK_AIR);

        assertFalse(immobilizer.isHolding(enemy.getUniqueId()));
        assertTrue(framework.cooldowns().isReady(abilityCooldownKey()));
        assertFalse(framework.cooldowns().isReady(victimImmunityKey()));
    }

    @Test
    void nakedInvisibleAndMovementImmuneTargetsAreRejected() {
        enemy.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 200, 0));
        use(Action.RIGHT_CLICK_AIR);
        assertFalse(immobilizer.isHolding(enemy.getUniqueId()));
        assertEquals(0, framework.cooldowns().activeCount());

        enemy.removePotionEffect(PotionEffectType.INVISIBILITY);
        MovementImmunityService.Registration immunity =
                framework.movementImmunities().grant(enemy.getUniqueId());
        use(Action.RIGHT_CLICK_AIR);
        assertFalse(immobilizer.isHolding(enemy.getUniqueId()));
        assertEquals(0, framework.cooldowns().activeCount());
        immunity.close();
    }

    @Test
    void rightClickUsesTheDocumentedForwardCone() {
        enemy.teleport(new Location(world, -3.0D, 64.0D, 0.0D));

        use(Action.RIGHT_CLICK_AIR);

        assertFalse(immobilizer.isHolding(immobilizerPlayer.getUniqueId()));
        assertEquals(0, framework.cooldowns().activeCount());
    }

    @Test
    void leftClickSlowsOnlyNearbyEnemiesAndConsumesCooldown() {
        PlayerInteractEvent interaction = use(Action.LEFT_CLICK_AIR);

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertEffect(enemy, PotionEffectType.SLOWNESS, 2, 100);
        assertNull(ally.getPotionEffect(PotionEffectType.SLOWNESS));
        assertNull(outsideEnemy.getPotionEffect(PotionEffectType.SLOWNESS));
        assertEquals(1, framework.cooldowns().activeCount());
    }

    @Test
    void leftClickMissStillConsumesCooldownAndHonorsMovementImmunity() {
        MovementImmunityService.Registration immunity =
                framework.movementImmunities().grant(enemy.getUniqueId());
        outsideEnemy.teleport(new Location(world, 12.0D, 64.0D, 0.0D));

        use(Action.LEFT_CLICK_AIR);

        assertNull(enemy.getPotionEffect(PotionEffectType.SLOWNESS));
        assertFalse(framework.cooldowns().isReady(abilityCooldownKey()));
        immunity.close();
    }

    @Test
    void targetDeathOrCasterClassChangeReleasesBothPlayersAndRoundClearsState() {
        use(Action.RIGHT_CLICK_AIR);
        server.getPluginManager().callEvent(deathEvent(
                enemy, ally, melee(ally, enemy, 8.0D)));
        assertFalse(framework.movementStatuses().isImmobilized(
                immobilizerPlayer.getUniqueId()));
        assertFalse(framework.movementStatuses().isImmobilized(enemy.getUniqueId()));

        framework.cooldowns().reset(abilityCooldownKey());
        framework.cooldowns().reset(victimImmunityKey());
        use(Action.RIGHT_CLICK_AIR);
        framework.players().activate(
                immobilizerPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertFalse(framework.movementStatuses().isImmobilized(enemy.getUniqueId()));
        assertTrue(framework.cooldowns().activeCount() > 0);

        framework.endRound();
        assertEquals(0, framework.cooldowns().activeCount());
        assertFalse(framework.movementStatuses().isImmobilized(enemy.getUniqueId()));
    }

    @Test
    void sharedLockPreventsAssassinLeapWithoutStartingItsCooldown() {
        framework.players().activate(enemy.getUniqueId(), OfficialClassIds.ASSASSIN);
        framework.loadouts().apply(enemy, assassin.loadout(), Map.of(), Color.BLUE);
        enemy.setVelocity(new Vector());
        use(Action.RIGHT_CLICK_AIR);

        PlayerInteractEvent leap = new PlayerInteractEvent(
                enemy,
                Action.RIGHT_CLICK_AIR,
                enemy.getInventory().getItem(4),
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(leap);

        assertEquals(new Vector(), enemy.getVelocity());
        assertTrue(framework.cooldowns().isReady(new CooldownKey(
                OfficialClassIds.ASSASSIN,
                "leap",
                CooldownScope.PLAYER,
                enemy.getUniqueId().toString())));
    }

    private PlayerMock addPlayer(String name, double x, double z, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, z));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private PlayerInteractEvent use(Action action) {
        PlayerInteractEvent event = new PlayerInteractEvent(
                immobilizerPlayer,
                action,
                immobilizerPlayer.getInventory().getItem(4),
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private CooldownKey abilityCooldownKey() {
        return new CooldownKey(
                OfficialClassIds.IMMOBILIZER,
                "immobilizer",
                CooldownScope.PLAYER,
                immobilizerPlayer.getUniqueId().toString());
    }

    private CooldownKey victimImmunityKey() {
        return new CooldownKey(
                OfficialClassIds.IMMOBILIZER,
                "victim_immunity",
                CooldownScope.TARGET,
                enemy.getUniqueId().toString());
    }

    private static void assertEffect(
            PlayerMock player,
            PotionEffectType type,
            int amplifier,
            int minimumDuration
    ) {
        PotionEffect effect = player.getPotionEffect(type);
        assertNotNull(effect);
        assertEquals(amplifier, effect.getAmplifier());
        assertTrue(effect.getDuration() >= minimumDuration);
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

    @SuppressWarnings("removal")
    private EntityDamageEvent fall(PlayerMock player) {
        return new EntityDamageEvent(
                player,
                EntityDamageEvent.DamageCause.FALL,
                DamageSource.builder(DamageType.FALL).build(),
                10.0D);
    }
}
