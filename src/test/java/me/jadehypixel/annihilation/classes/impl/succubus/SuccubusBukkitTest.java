package me.jadehypixel.annihilation.classes.impl.succubus;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.CombatService;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SuccubusBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock caster;
    private PlayerMock enemy;
    private PlayerMock secondEnemy;
    private PlayerMock ally;
    private SuccubusClass succubus;
    private ClassFramework framework;
    private SimulatedCombatService combat;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final Map<UUID, Double> armorPoints = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        caster = addPlayer("SuccubusTester", 0.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 2.0D, TeamId.BLUE);
        secondEnemy = addPlayer("SecondEnemy", 3.0D, TeamId.BLUE);
        ally = addPlayer("AllyTester", 1.0D, TeamId.RED);

        succubus = new SuccubusClass(
                player -> armorPoints.getOrDefault(player.getUniqueId(), 0.0D));
        combat = new SimulatedCombatService();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(succubus);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0,
                        Set.of(OfficialClassIds.SUCCUBUS),
                        Set.of(),
                        false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)),
                combat);
        framework.players().select(caster.getUniqueId(), OfficialClassIds.SUCCUBUS);
        framework.players().activateSelected(caster.getUniqueId());
        framework.loadouts().apply(caster, succubus.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTaggedRedDyeAndCompleteWoodenLoadout() {
        ItemStack item = caster.getInventory().getItem(4);

        assertEquals(Material.RED_DYE, item.getType());
        assertEquals(SuccubusClass.LIFE_DRAIN,
                framework.itemTagger().identify(item).orElseThrow());
        assertEquals(Material.WOODEN_SWORD, caster.getInventory().getItem(0).getType());
        assertEquals(Material.WOODEN_SHOVEL, caster.getInventory().getItem(3).getType());
        assertEquals(Material.AIR, caster.getInventory().getItemInOffHand().getType());
    }

    @Test
    void exactThirtyPercentExecuteKillsAndTransfersRemainingHealth() {
        caster.setHealth(10.0D);
        enemy.setHealth(6.0D);

        PlayerInteractEntityEvent interaction = interact(enemy, EquipmentSlot.HAND);

        assertTrue(interaction.isCancelled());
        assertTrue(enemy.isDead() || enemy.getHealth() <= 0.0D);
        assertEquals(16.0D, caster.getHealth(), 1.0E-9D);
        assertFalse(framework.cooldowns().isReady(cooldownKey()));
        Duration remaining = framework.cooldowns().remaining(cooldownKey());
        assertTrue(remaining.compareTo(Duration.ofSeconds(59)) > 0);
        assertTrue(remaining.compareTo(Duration.ofSeconds(60)) <= 0);
    }

    @Test
    void aboveThirtyPercentDealsTargetCurrentHealthAsTrueSelfDamage() {
        caster.setHealth(20.0D);
        caster.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 200, 4));
        enemy.setHealth(7.0D);

        interact(enemy, EquipmentSlot.HAND);

        assertEquals(13.0D, caster.getHealth(), 1.0E-9D);
        assertEquals(7.0D, enemy.getHealth(), 1.0E-9D);
        assertFalse(framework.cooldowns().isReady(cooldownKey()));
    }

    @Test
    void thresholdScalesToFortyMaximumHealthAndHealingCapsAtMaximum() {
        enemy.getAttribute(Attribute.MAX_HEALTH).setBaseValue(40.0D);
        enemy.setHealth(12.0D);
        caster.setHealth(18.0D);

        interact(enemy, EquipmentSlot.HAND);

        assertTrue(enemy.isDead() || enemy.getHealth() <= 0.0D);
        assertEquals(20.0D, caster.getHealth(), 1.0E-9D);
    }

    @Test
    void documentedOffHandDyeActivatesWhileSwordRemainsInMainHand() {
        ItemStack dye = caster.getInventory().getItem(4).clone();
        caster.getInventory().setItemInOffHand(dye);
        caster.getInventory().setItemInMainHand(new ItemStack(Material.WOODEN_SWORD));
        enemy.setHealth(6.0D);

        interact(enemy, EquipmentSlot.OFF_HAND);

        assertTrue(enemy.isDead() || enemy.getHealth() <= 0.0D);
        assertFalse(framework.cooldowns().isReady(cooldownKey()));
    }

    @Test
    void allyNakedInvisibleAndGhostLikeTargetsAreRejectedWithoutCooldown() {
        interact(ally, EquipmentSlot.HAND);
        assertTrue(framework.cooldowns().isReady(cooldownKey()));

        enemy.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 200, 0));
        interact(enemy, EquipmentSlot.HAND);
        assertTrue(framework.cooldowns().isReady(cooldownKey()));

        enemy.removePotionEffect(PotionEffectType.INVISIBILITY);
        armorPoints.put(enemy.getUniqueId(), 1.0D);
        enemy.setGameMode(GameMode.SPECTATOR);
        interact(enemy, EquipmentSlot.HAND);
        assertTrue(framework.cooldowns().isReady(cooldownKey()));

        enemy.setGameMode(GameMode.SURVIVAL);
        enemy.setInvulnerable(true);
        interact(enemy, EquipmentSlot.HAND);
        assertTrue(framework.cooldowns().isReady(cooldownKey()));
    }

    @Test
    void armoredInvisibleEnemyRemainsEligibleUnderObviousOsmiumRule() {
        armorPoints.put(enemy.getUniqueId(), 1.0D);
        enemy.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 200, 0));
        enemy.setHealth(6.0D);

        interact(enemy, EquipmentSlot.HAND);

        assertTrue(enemy.isDead() || enemy.getHealth() <= 0.0D);
        assertFalse(framework.cooldowns().isReady(cooldownKey()));
    }

    @Test
    void cancelledExecuteConsumesValidUseButDoesNotHeal() {
        caster.setHealth(10.0D);
        enemy.setHealth(6.0D);
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onDamage(EntityDamageEvent event) {
                if (event.getEntity().equals(enemy)
                        && event.getDamageSource().getDamageType() == DamageType.GENERIC_KILL) {
                    event.setCancelled(true);
                }
            }
        }, plugin);

        interact(enemy, EquipmentSlot.HAND);

        assertEquals(6.0D, enemy.getHealth(), 1.0E-9D);
        assertEquals(10.0D, caster.getHealth(), 1.0E-9D);
        assertFalse(framework.cooldowns().isReady(cooldownKey()));
    }

    @Test
    void healthDisplayShowsOnlyEnemyHealthAndCleansUpOnClassChange() {
        enemy.setHealth(7.5D);
        ally.setHealth(5.0D);
        server.getScheduler().performTicks(1L);

        Objective objective = caster.getScoreboard()
                .getObjective(SuccubusClass.HEALTH_OBJECTIVE);
        assertNotNull(objective);
        assertEquals(DisplaySlot.BELOW_NAME, objective.getDisplaySlot());
        assertEquals(8, objective.getScore(enemy.getName()).getScore());
        assertFalse(objective.getScore(ally.getName()).isScoreSet());

        teams.put(secondEnemy.getUniqueId(), TeamId.RED);
        server.getScheduler().performTicks(5L);
        assertFalse(objective.getScore(secondEnemy.getName()).isScoreSet());

        framework.players().activate(caster.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertNull(caster.getScoreboard().getObjective(SuccubusClass.HEALTH_OBJECTIVE));
    }

    @Test
    void cooldownBlocksRepeatedAttemptAndRoundClearsCooldownAndDisplay() {
        enemy.setHealth(7.0D);
        interact(enemy, EquipmentSlot.HAND);
        double healthAfterFailure = caster.getHealth();

        interact(enemy, EquipmentSlot.HAND);
        assertEquals(healthAfterFailure, caster.getHealth(), 1.0E-9D);

        framework.endRound();
        assertTrue(framework.cooldowns().isReady(cooldownKey()));
        assertNull(caster.getScoreboard().getObjective(SuccubusClass.HEALTH_OBJECTIVE));
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        player.setScoreboard(server.getScoreboardManager().getNewScoreboard());
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private PlayerInteractEntityEvent interact(PlayerMock target, EquipmentSlot hand) {
        if (hand == EquipmentSlot.HAND
                && !framework.itemTagger().is(
                caster.getInventory().getItemInMainHand(), SuccubusClass.LIFE_DRAIN)) {
            caster.getInventory().setItemInMainHand(
                    caster.getInventory().getItem(4).clone());
        }
        PlayerInteractEntityEvent event = new PlayerInteractEntityEvent(caster, target, hand);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private CooldownKey cooldownKey() {
        return new CooldownKey(
                OfficialClassIds.SUCCUBUS,
                "life_drain",
                CooldownScope.PLAYER,
                caster.getUniqueId().toString());
    }

    private final class SimulatedCombatService implements CombatService {
        @Override
        public void damage(Player attacker, Entity target, ClassDamage damage) {
            if (!(target instanceof Player player)) {
                return;
            }
            DamageSource.Builder source = DamageSource.builder(DamageType.GENERIC_KILL);
            if (damage.awardsKillCredit()) {
                source.withCausingEntity(attacker).withDirectEntity(attacker);
            }
            EntityDamageEvent event = new EntityDamageEvent(
                    player,
                    EntityDamageEvent.DamageCause.KILL,
                    source.build(),
                    damage.amount());
            server.getPluginManager().callEvent(event);
            if (!event.isCancelled()) {
                player.setHealth(Math.max(0.0D, player.getHealth() - event.getFinalDamage()));
            }
        }

        @Override
        public boolean isCombatTagged(Player player) {
            return false;
        }
    }
}
