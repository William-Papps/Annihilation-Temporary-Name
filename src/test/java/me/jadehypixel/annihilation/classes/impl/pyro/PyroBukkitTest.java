package me.jadehypixel.annihilation.classes.impl.pyro;

import io.papermc.paper.datacomponent.DataComponentTypes;
import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.combat.ClassDamage;
import me.jadehypixel.annihilation.combat.DamageKind;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.support.RecordingCombatService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Arrow;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PyroBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock pyroPlayer;
    private PlayerMock enemy;
    private PlayerMock burningEnemy;
    private PlayerMock ally;
    private PlayerMock outsideEnemy;
    private PyroClass pyro;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private RecordingCombatService combat;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        pyroPlayer = addPlayer("PyroTester", 0.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 2.0D, TeamId.BLUE);
        burningEnemy = addPlayer("BurningEnemy", 3.0D, TeamId.BLUE);
        ally = addPlayer("AllyTester", 4.0D, TeamId.RED);
        outsideEnemy = addPlayer("OutsideEnemy", 6.0D, TeamId.BLUE);

        plugin.getConfig().set("classes.pyro.melee.ignite-chance", 1.0D);
        pyro = new PyroClass();
        combat = new RecordingCombatService();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(pyro);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0,
                        Set.of(OfficialClassIds.PYRO),
                        Set.of(),
                        false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)),
                combat);
        framework.players().select(pyroPlayer.getUniqueId(), OfficialClassIds.PYRO);
        framework.players().activateSelected(pyroPlayer.getUniqueId());
        framework.loadouts().apply(pyroPlayer, pyro.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesStoneSwordTaggedFirestormHealingPotionAndSwordBlocking() {
        ItemStack sword = pyroPlayer.getInventory().getItem(0);
        ItemStack firestorm = pyroPlayer.getInventory().getItem(4);
        PotionMeta potion = assertInstanceOf(
                PotionMeta.class, pyroPlayer.getInventory().getItem(5).getItemMeta());

        assertEquals(Material.STONE_SWORD, sword.getType());
        assertTrue(sword.hasData(DataComponentTypes.BLOCKS_ATTACKS));
        assertEquals(Material.FIRE_CHARGE, firestorm.getType());
        assertEquals(PyroClass.FIRESTORM,
                framework.itemTagger().identify(firestorm).orElseThrow());
        assertEquals(PotionType.HEALING, potion.getBasePotionType());
    }

    @Test
    void cancelsCombustionAndEveryFireDamageCauseButNotPhysicalHits() {
        pyroPlayer.setFireTicks(100);
        EntityDamageEvent fire = damageEvent(
                pyroPlayer,
                EntityDamageEvent.DamageCause.FIRE_TICK,
                DamageType.ON_FIRE,
                1.0D);
        server.getPluginManager().callEvent(fire);
        assertTrue(fire.isCancelled());
        assertEquals(0, pyroPlayer.getFireTicks());

        EntityCombustByEntityEvent combust = new EntityCombustByEntityEvent(enemy, pyroPlayer, 5.0F);
        server.getPluginManager().callEvent(combust);
        assertTrue(combust.isCancelled());

        EntityDamageByEntityEvent physical = melee(enemy, pyroPlayer, 5.0D);
        server.getPluginManager().callEvent(physical);
        assertFalse(physical.isCancelled());
    }

    @Test
    void meleeIgnitesOnlyEnemyPlayersAndTracksThePyroOwner() {
        server.getPluginManager().callEvent(melee(pyroPlayer, enemy, 5.0D));
        assertEquals(60, enemy.getFireTicks());
        assertEquals(
                pyroPlayer.getUniqueId(),
                framework.fires().ownerOf(enemy.getUniqueId()).orElseThrow());

        server.getPluginManager().callEvent(melee(pyroPlayer, ally, 5.0D));
        assertTrue(ally.getFireTicks() <= 0);

        framework.players().activate(pyroPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        server.getPluginManager().callEvent(melee(pyroPlayer, burningEnemy, 5.0D));
        assertTrue(burningEnemy.getFireTicks() <= 0);
    }

    @Test
    void bowProjectileBurnsEnemyForTwentySecondsEvenAfterClassChange() {
        ItemStack bow = new ItemStack(Material.BOW);
        Arrow arrow = world.spawn(pyroPlayer.getEyeLocation(), Arrow.class);
        arrow.setShooter(pyroPlayer);
        server.getPluginManager().callEvent(new EntityShootBowEvent(
                pyroPlayer,
                bow,
                new ItemStack(Material.ARROW),
                arrow,
                EquipmentSlot.HAND,
                1.0F,
                true));
        assertTrue(arrow.getFireTicks() >= 1_200);

        framework.players().activate(pyroPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        server.getPluginManager().callEvent(new ProjectileHitEvent(arrow, enemy, null, null));
        assertEquals(400, enemy.getFireTicks());
        assertEquals(
                pyroPlayer.getUniqueId(),
                framework.fires().ownerOf(enemy.getUniqueId()).orElseThrow());
    }

    @Test
    void pyroArrowCombustionIsRejectedForAllies() {
        ItemStack bow = new ItemStack(Material.BOW);
        Arrow arrow = world.spawn(pyroPlayer.getEyeLocation(), Arrow.class);
        arrow.setShooter(pyroPlayer);
        server.getPluginManager().callEvent(new EntityShootBowEvent(
                pyroPlayer,
                bow,
                new ItemStack(Material.ARROW),
                arrow,
                EquipmentSlot.HAND,
                1.0F,
                true));

        EntityCombustByEntityEvent combust = new EntityCombustByEntityEvent(arrow, ally, 5.0F);
        server.getPluginManager().callEvent(combust);
        assertTrue(combust.isCancelled());
    }

    @Test
    void firestormBurnsNewEnemiesDamagesBurningEnemiesAndProtectsAllies() {
        burningEnemy.setFireTicks(100);
        ally.setFireTicks(100);
        ally.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 400, 1));

        PlayerInteractEvent interaction = activateFirestorm();

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertEquals(120, enemy.getFireTicks());
        assertEquals(List.of(new RecordingCombatService.Hit(
                pyroPlayer.getUniqueId(),
                burningEnemy.getUniqueId(),
                new ClassDamage(4.0D, DamageKind.FIRE, false, false, true))), combat.hits());
        assertEquals(0, ally.getFireTicks());
        PotionEffect resistance = ally.getPotionEffect(PotionEffectType.FIRE_RESISTANCE);
        assertEquals(1, resistance.getAmplifier());
        assertTrue(resistance.getDuration() >= 400);
        assertTrue(outsideEnemy.getFireTicks() <= 0);
        assertEquals(1, framework.cooldowns().activeCount());
    }

    @Test
    void classChangePreservesFirestormCooldownAndRoundEndClearsSharedFireOwnership() {
        activateFirestorm();
        assertTrue(framework.fires().activeOwnershipCount() > 0);
        framework.players().activate(pyroPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertEquals(1, framework.cooldowns().activeCount());

        framework.endRound();
        assertEquals(0, framework.cooldowns().activeCount());
        assertEquals(0, framework.fires().activeOwnershipCount());
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private PlayerInteractEvent activateFirestorm() {
        PlayerInteractEvent event = new PlayerInteractEvent(
                pyroPlayer,
                Action.RIGHT_CLICK_AIR,
                pyroPlayer.getInventory().getItem(4),
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private EntityDamageEvent damageEvent(
            PlayerMock target,
            EntityDamageEvent.DamageCause cause,
            DamageType type,
            double amount
    ) {
        return new EntityDamageEvent(target, cause, DamageSource.builder(type).build(), amount);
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
}
