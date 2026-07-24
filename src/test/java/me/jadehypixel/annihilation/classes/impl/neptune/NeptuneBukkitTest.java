package me.jadehypixel.annihilation.classes.impl.neptune;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.combat.DamageKind;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.support.RecordingCombatService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityAirChangeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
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
import org.mockbukkit.mockbukkit.entity.TridentMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NeptuneBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock neptunePlayer;
    private PlayerMock enemy;
    private NeptuneClass neptune;
    private ClassFramework framework;
    private RecordingCombatService combat;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        neptunePlayer = addPlayer("NeptuneTester", 0.5D, 64.0D, 0.5D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 10.5D, 64.0D, 0.5D, TeamId.BLUE);
        neptune = new NeptuneClass(new NeptuneEnvironmentProbe() {
            @Override
            public boolean inWater(org.bukkit.entity.Player player) {
                return player.getLocation().getBlock().getType() == Material.WATER;
            }

            @Override
            public boolean inLava(org.bukkit.entity.Player player) {
                return player.getLocation().getBlock().getType() == Material.LAVA;
            }

            @Override
            public boolean underwater(org.bukkit.entity.Player player) {
                return player.getEyeLocation().getBlock().getType() == Material.WATER;
            }

            @Override
            public boolean inRain(org.bukkit.entity.Player player) {
                return false;
            }
        });
        combat = new RecordingCombatService();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(neptune);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.NEPTUNE), Set.of(), false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)),
                combat);
        framework.players().select(neptunePlayer.getUniqueId(), OfficialClassIds.NEPTUNE);
        framework.players().activateSelected(neptunePlayer.getUniqueId());
        framework.loadouts().apply(neptunePlayer, neptune.loadout(), Map.of(), Color.RED);
        framework.players().activate(enemy.getUniqueId(), OfficialClassIds.CIVILIAN);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesThePublishedStarterInventory() {
        assertEquals(Material.STONE_SWORD, neptunePlayer.getInventory().getItem(0).getType());
        assertEquals(Material.WOODEN_SHOVEL, neptunePlayer.getInventory().getItem(3).getType());
        assertEquals(NeptuneClass.GROUND_FREEZE, framework.itemTagger().identify(
                neptunePlayer.getInventory().getItem(4)).orElseThrow());
        ItemStack tidebringer = neptunePlayer.getInventory().getItem(5);
        assertEquals(Material.TRIDENT, tidebringer.getType());
        assertEquals(NeptuneClass.TIDEBRINGER,
                framework.itemTagger().identify(tidebringer).orElseThrow());
        assertTrue(tidebringer.containsEnchantment(Enchantment.RIPTIDE));
        assertEquals(10, neptunePlayer.getInventory().getItem(6).getAmount());
        assertEquals(Material.LILY_PAD, neptunePlayer.getInventory().getItem(6).getType());
    }

    @Test
    void groundFreezeCreatesPublishedCardinalAreaAndRestoresFluidsAtExpiry() {
        for (int x = -3; x <= 3; x++) {
            for (int z = -1; z <= 9; z++) {
                world.getBlockAt(x, 63, z).setType(Material.WATER, false);
            }
        }
        toggleGroundFreeze();
        assertTrue(neptune.groundFreezeEnabled(neptunePlayer.getUniqueId()));

        Location from = neptunePlayer.getLocation();
        Location to = from.clone().add(0.0D, 0.0D, 1.0D);
        neptunePlayer.teleport(to);
        server.getPluginManager().callEvent(new PlayerMoveEvent(neptunePlayer, from, to));

        assertEquals(77, neptune.frozenBlockCount());
        assertEquals(Material.ICE, world.getBlockAt(0, 63, 9).getType());
        BlockState replaced = world.getBlockAt(1, 63, 9).getState();
        world.getBlockAt(1, 63, 9).setType(Material.STONE, false);
        server.getPluginManager().callEvent(new BlockPlaceEvent(
                world.getBlockAt(1, 63, 9),
                replaced,
                world.getBlockAt(1, 62, 9),
                new ItemStack(Material.STONE),
                neptunePlayer,
                true,
                EquipmentSlot.HAND));
        assertEquals(76, neptune.frozenBlockCount());
        server.getScheduler().performTicks(59L);
        assertEquals(Material.ICE, world.getBlockAt(0, 63, 9).getType());
        server.getScheduler().performTicks(1L);
        assertEquals(0, neptune.frozenBlockCount());
        assertEquals(Material.WATER, world.getBlockAt(0, 63, 9).getType());
        assertEquals(Material.STONE, world.getBlockAt(1, 63, 9).getType());
    }

    @Test
    void groundFreezeIsDisabledOnClassChangeAndRoundEndRestoresIce() {
        world.getBlockAt(0, 63, 1).setType(Material.LAVA, false);
        toggleGroundFreeze();
        Location from = neptunePlayer.getLocation();
        Location to = from.clone().add(0.0D, 0.0D, 1.0D);
        neptunePlayer.teleport(to);
        server.getPluginManager().callEvent(new PlayerMoveEvent(neptunePlayer, from, to));
        assertEquals(Material.ICE, world.getBlockAt(0, 63, 1).getType());

        framework.players().activate(neptunePlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertFalse(neptune.groundFreezeEnabled(neptunePlayer.getUniqueId()));
        framework.endRound();
        assertEquals(Material.LAVA, world.getBlockAt(0, 63, 1).getType());
    }

    @Test
    void airNeverFallsBelowMaximumWhileNeptuneIsActive() {
        neptunePlayer.setRemainingAir(200);
        EntityAirChangeEvent event = new EntityAirChangeEvent(neptunePlayer, 199);

        server.getPluginManager().callEvent(event);

        assertEquals(neptunePlayer.getMaximumAir(), event.getAmount());
    }

    @Test
    void swimmingPassiveAppliesAnInvisibleMobilityBuffInWater() {
        world.getBlockAt(neptunePlayer.getLocation()).setType(Material.WATER, false);

        server.getScheduler().performTicks(5L);

        PotionEffect effect = neptunePlayer.getPotionEffect(PotionEffectType.DOLPHINS_GRACE);
        assertNotNull(effect);
        assertEquals(0, effect.getAmplifier());
        assertFalse(effect.hasParticles());
        assertFalse(effect.hasIcon());
    }

    @Test
    void tidebringerUsesNativeEnchantmentsAndRiptideCooldown() {
        neptunePlayer.getInventory().setHeldItemSlot(5);
        ItemStack tidebringer = neptunePlayer.getInventory().getItemInMainHand();
        assertEquals(NeptuneTidebringerAbility.TideMode.RIPTIDE,
                neptune.tideMode(tidebringer));

        interact(Action.LEFT_CLICK_AIR, tidebringer);
        tidebringer = neptunePlayer.getInventory().getItemInMainHand();
        assertEquals(NeptuneTidebringerAbility.TideMode.CURSE_OF_THE_SEA,
                neptune.tideMode(tidebringer));
        assertTrue(tidebringer.containsEnchantment(Enchantment.LOYALTY));

        interact(Action.LEFT_CLICK_AIR, tidebringer);
        tidebringer = neptunePlayer.getInventory().getItemInMainHand();
        PlayerRiptideEvent first = new PlayerRiptideEvent(
                neptunePlayer, tidebringer, new Vector(0.0D, 1.0D, 0.0D));
        server.getPluginManager().callEvent(first);
        assertFalse(first.isCancelled());

        PlayerRiptideEvent second = new PlayerRiptideEvent(
                neptunePlayer, tidebringer, new Vector(0.0D, 1.0D, 0.0D));
        server.getPluginManager().callEvent(second);
        assertTrue(second.isCancelled());
    }

    @Test
    void curseDealsExactlyThreeHeartsAcrossEightSeconds() {
        TridentMock projectile = launchCurse();
        assertEquals(1, neptune.trackedProjectileCount());
        assertEquals(1, projectile.getLoyaltyLevel());

        server.getPluginManager().callEvent(
                new ProjectileHitEvent(projectile, enemy, null, null));
        assertEquals(1, neptune.activeCurseCount());
        server.getScheduler().performTicks(20L);
        assertEquals(1, combat.hits().size());
        server.getScheduler().performTicks(140L);

        assertEquals(8, combat.hits().size());
        assertEquals(6.0D, combat.hits().stream()
                .mapToDouble(hit -> hit.damage().amount()).sum(), 1.0E-9D);
        assertTrue(combat.hits().stream()
                .allMatch(hit -> hit.damage().kind() == DamageKind.DROWNING));
        assertEquals(0, neptune.activeCurseCount());
        assertEquals(0, neptune.trackedProjectileCount());
    }

    @Test
    void submergingBeforeTheFirstPulseCuresTheCurse() {
        TridentMock projectile = launchCurse();
        server.getPluginManager().callEvent(
                new ProjectileHitEvent(projectile, enemy, null, null));
        world.getBlockAt(enemy.getLocation().add(0.0D, 1.0D, 0.0D))
                .setType(Material.WATER, false);

        server.getScheduler().performTicks(20L);

        assertTrue(combat.hits().isEmpty());
        assertEquals(0, neptune.activeCurseCount());
    }

    private PlayerInteractEvent toggleGroundFreeze() {
        return interact(Action.RIGHT_CLICK_AIR, neptunePlayer.getInventory().getItem(4));
    }

    private PlayerInteractEvent interact(Action action, ItemStack item) {
        PlayerInteractEvent event = new PlayerInteractEvent(
                neptunePlayer,
                action,
                item,
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private TridentMock launchCurse() {
        neptunePlayer.getInventory().setHeldItemSlot(5);
        ItemStack tidebringer = neptunePlayer.getInventory().getItemInMainHand();
        interact(Action.LEFT_CLICK_AIR, tidebringer);
        tidebringer = neptunePlayer.getInventory().getItemInMainHand();
        TridentMock projectile = new TridentMock(server, UUID.randomUUID());
        projectile.setShooter(neptunePlayer);
        PlayerLaunchProjectileEvent launch = new PlayerLaunchProjectileEvent(
                neptunePlayer, tidebringer, projectile);
        server.getPluginManager().callEvent(launch);
        assertFalse(launch.isCancelled());
        return projectile;
    }

    private PlayerMock addPlayer(String name, double x, double y, double z, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, y, z));
        teams.put(player.getUniqueId(), team);
        return player;
    }
}
