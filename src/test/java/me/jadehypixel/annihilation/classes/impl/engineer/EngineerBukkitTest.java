package me.jadehypixel.annihilation.classes.impl.engineer;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.combat.DamageKind;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.support.RecordingCombatService;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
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
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EngineerBukkitTest {
    private static final LocationSeed CHARGE_ORIGIN =
            new LocationSeed(10.5D, 64.5D, 10.5D);

    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock engineerPlayer;
    private PlayerMock ally;
    private PlayerMock enemy;
    private PlayerMock farEnemy;
    private EngineerClass engineer;
    private ClassFramework framework;
    private RecordingCombatService combat;
    private RecordingDefense defense;
    private AtomicBoolean suppressMartyrdom;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final Map<UUID, FakeCharge> launched = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        plugin.getConfig().set("classes.engineer.bunker-buster.cooldown-seconds", 0);
        world = server.addSimpleWorld("world");
        engineerPlayer = addPlayer("EngineerTester", 0.5D, 65.0D, 0.5D, TeamId.RED);
        ally = addPlayer("EngineerAlly", 9.5D, 65.0D, 10.5D, TeamId.RED);
        enemy = addPlayer("EngineerEnemy", 11.5D, 65.0D, 10.5D, TeamId.BLUE);
        farEnemy = addPlayer("EngineerFarEnemy", 20.5D, 65.0D, 10.5D, TeamId.BLUE);
        defense = new RecordingDefense();
        suppressMartyrdom = new AtomicBoolean();
        EngineerChargeLauncher launcher = (owner, velocity) -> {
            ArmorStand entity = world.spawn(CHARGE_ORIGIN.location(world), ArmorStand.class);
            entity.setGravity(false);
            FakeCharge handle = new FakeCharge(entity);
            launched.put(entity.getUniqueId(), handle);
            return handle;
        };
        engineer = new EngineerClass(ignored -> suppressMartyrdom.get(), defense, launcher);
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(engineer);
        registry.freeze();
        combat = new RecordingCombatService();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0, Set.of(OfficialClassIds.ENGINEER), Set.of(), false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)),
                combat);
        framework.players().select(
                engineerPlayer.getUniqueId(), OfficialClassIds.ENGINEER);
        framework.players().activateSelected(engineerPlayer.getUniqueId());
        framework.loadouts().apply(
                engineerPlayer, engineer.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesStoneSwordBunkerBusterAndEvertoolWithoutRedundantWoodTools() {
        assertEquals(Material.STONE_SWORD, engineerPlayer.getInventory().getItem(0).getType());
        assertEquals(Material.TNT, engineerPlayer.getInventory().getItem(1).getType());
        assertEquals(EngineerClass.BUNKER_BUSTER,
                framework.itemTagger().identify(
                        engineerPlayer.getInventory().getItem(1)).orElseThrow());
        assertEquals(Material.BLAZE_ROD, engineerPlayer.getInventory().getItem(2).getType());
        assertEquals(EngineerClass.EVERTOOL,
                framework.itemTagger().identify(
                        engineerPlayer.getInventory().getItem(2)).orElseThrow());
        assertTrue(engineerPlayer.getInventory().getItem(2).getItemMeta().isUnbreakable());
        assertNull(engineerPlayer.getInventory().getItem(3));
        assertEquals(Material.COMPASS, engineerPlayer.getInventory().getItem(8).getType());
    }

    @Test
    void evertoolTransformsWhileRetainingIdentityAndCannotTakeDurability() {
        engineerPlayer.getInventory().setHeldItemSlot(2);
        Block stone = world.getBlockAt(1, 64, 0);
        stone.setType(Material.STONE, false);
        damageBlock(stone);
        ItemStack pickaxe = engineerPlayer.getInventory().getItemInMainHand();
        assertEquals(Material.STONE_PICKAXE, pickaxe.getType());
        assertEquals(EngineerClass.EVERTOOL,
                framework.itemTagger().identify(pickaxe).orElseThrow());

        Block wool = world.getBlockAt(2, 64, 0);
        wool.setType(Material.WHITE_WOOL, false);
        damageBlock(wool);
        ItemStack shears = engineerPlayer.getInventory().getItemInMainHand();
        assertEquals(Material.SHEARS, shears.getType());
        assertEquals(EngineerClass.EVERTOOL,
                framework.itemTagger().identify(shears).orElseThrow());

        PlayerItemDamageEvent wear = new PlayerItemDamageEvent(
                engineerPlayer, shears, 1, 1);
        server.getPluginManager().callEvent(wear);
        assertTrue(wear.isCancelled());
    }

    @Test
    void selectionCyclesAndFuseBeginsOnlyAfterLandingForExactlyNineteenTicks() {
        assertEquals(EngineerChargeType.DYNAMITE,
                engineer.selectedCharge(engineerPlayer.getUniqueId()));
        interact(Action.LEFT_CLICK_AIR);
        assertEquals(EngineerChargeType.C4,
                engineer.selectedCharge(engineerPlayer.getUniqueId()));
        interact(Action.LEFT_CLICK_AIR);
        assertEquals(EngineerChargeType.NUKE,
                engineer.selectedCharge(engineerPlayer.getUniqueId()));
        interact(Action.LEFT_CLICK_AIR);
        assertEquals(EngineerChargeType.DYNAMITE,
                engineer.selectedCharge(engineerPlayer.getUniqueId()));

        interact(Action.RIGHT_CLICK_AIR);
        FakeCharge charge = onlyCharge();
        server.getScheduler().performTicks(100L);
        assertEquals(1, engineer.activeChargeCount());
        assertEquals(0, charge.begunFuseTicks);

        charge.grounded = true;
        server.getScheduler().performTicks(1L);
        assertEquals(19, charge.begunFuseTicks);
        server.getScheduler().performTicks(17L);
        assertEquals(1, engineer.activeChargeCount());
        server.getScheduler().performTicks(1L);
        assertEquals(0, engineer.activeChargeCount());
    }

    @Test
    void dynamiteDestroysOnlyEnemyPlacedBlocksInsideItsExactRadius() {
        Block friendly = place(engineerPlayer, 10, 64, 10, Material.RED_WOOL);
        Block enemyInside = place(enemy, 11, 64, 10, Material.BLUE_WOOL);
        Block enemyOutside = place(enemy, 13, 64, 10, Material.BLUE_WOOL);
        Block natural = world.getBlockAt(10, 64, 11);
        natural.setType(Material.STONE, false);

        launchAndLandDynamite();
        server.getScheduler().performTicks(18L);

        assertEquals(Material.RED_WOOL, friendly.getType());
        assertEquals(Material.AIR, enemyInside.getType());
        assertEquals(Material.BLUE_WOOL, enemyOutside.getType());
        assertEquals(Material.STONE, natural.getType());
    }

    @Test
    void bunkerBusterUsesEnemyOnlyAttributedExplosionDamage() {
        launchAndLandDynamite();
        server.getScheduler().performTicks(18L);

        assertEquals(1, combat.hits().size());
        RecordingCombatService.Hit hit = combat.hits().getFirst();
        assertEquals(enemy.getUniqueId(), hit.targetId());
        assertEquals(6.0D, hit.damage().amount());
        assertEquals(DamageKind.EXPLOSION, hit.damage().kind());
        assertTrue(hit.damage().awardsKillCredit());
    }

    @Test
    void onlyEnemiesCanInstantlyDefuseACharge() {
        interact(Action.RIGHT_CLICK_AIR);
        FakeCharge charge = onlyCharge();

        PlayerInteractEntityEvent allyUse = new PlayerInteractEntityEvent(
                ally, charge.entity, EquipmentSlot.HAND);
        server.getPluginManager().callEvent(allyUse);
        assertFalse(allyUse.isCancelled());
        assertEquals(1, engineer.activeChargeCount());

        PlayerInteractEntityEvent enemyUse = new PlayerInteractEntityEvent(
                enemy, charge.entity, EquipmentSlot.HAND);
        server.getPluginManager().callEvent(enemyUse);
        assertTrue(enemyUse.isCancelled());
        assertEquals(0, engineer.activeChargeCount());
    }

    @Test
    void enemyDelayFieldHighlightsDynamiteButAutomaticallyDefusesC4() {
        defense.highlight = true;
        defense.defuseNonDynamite = true;
        interact(Action.RIGHT_CLICK_AIR);
        FakeCharge dynamite = onlyCharge();
        dynamite.grounded = true;
        server.getScheduler().performTicks(1L);
        assertEquals(1, engineer.activeChargeCount());
        assertTrue(dynamite.entity.isGlowing());

        PlayerInteractEntityEvent clear = new PlayerInteractEntityEvent(
                enemy, dynamite.entity, EquipmentSlot.HAND);
        server.getPluginManager().callEvent(clear);
        interact(Action.LEFT_CLICK_AIR);
        interact(Action.RIGHT_CLICK_AIR);
        FakeCharge c4 = onlyCharge();
        c4.grounded = true;
        server.getScheduler().performTicks(1L);
        assertEquals(0, engineer.activeChargeCount());
        assertTrue(defense.sawNonDynamite);
    }

    @Test
    void martyrdomDealsTwoTrueDamageWithinFiveBlocksAndSkipsSuppressedKill() {
        ally.teleport(new Location(world, 2.5D, 65.0D, 0.5D));
        enemy.teleport(new Location(world, 4.5D, 65.0D, 0.5D));
        farEnemy.teleport(new Location(world, 6.5D, 65.0D, 0.5D));

        server.getPluginManager().callEvent(death(engineerPlayer));
        assertEquals(1, combat.hits().size());
        assertEquals(enemy.getUniqueId(), combat.hits().getFirst().targetId());
        assertEquals(2.0D, combat.hits().getFirst().damage().amount());
        assertEquals(DamageKind.TRUE, combat.hits().getFirst().damage().kind());

        combat.clear();
        suppressMartyrdom.set(true);
        server.getPluginManager().callEvent(death(engineerPlayer));
        assertTrue(combat.hits().isEmpty());
    }

    @Test
    void thrownChargeSurvivesClassExitButRoundEndClearsChargesOwnershipAndCooldown() {
        place(enemy, 11, 64, 10, Material.BLUE_WOOL);
        interact(Action.RIGHT_CLICK_AIR);
        assertEquals(1, engineer.activeChargeCount());
        assertEquals(1, engineer.ownedBlockCount());

        framework.players().activate(
                engineerPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertEquals(1, engineer.activeChargeCount());
        assertEquals(EngineerChargeType.DYNAMITE,
                engineer.selectedCharge(engineerPlayer.getUniqueId()));

        framework.endRound();
        assertEquals(0, engineer.activeChargeCount());
        assertEquals(0, engineer.ownedBlockCount());
        assertTrue(framework.cooldowns().isReady(new me.jadehypixel.annihilation.classes.cooldown.CooldownKey(
                OfficialClassIds.ENGINEER,
                "bunker_buster",
                me.jadehypixel.annihilation.classes.cooldown.CooldownScope.PLAYER,
                engineerPlayer.getUniqueId().toString())));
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

    private PlayerInteractEvent interact(Action action) {
        engineerPlayer.getInventory().setHeldItemSlot(1);
        PlayerInteractEvent event = new PlayerInteractEvent(
                engineerPlayer,
                action,
                engineerPlayer.getInventory().getItemInMainHand(),
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        assertEquals(Event.Result.DENY, event.useItemInHand());
        return event;
    }

    private void damageBlock(Block block) {
        ItemStack held = engineerPlayer.getInventory().getItemInMainHand();
        BlockDamageEvent event = new BlockDamageEvent(
                engineerPlayer, block, BlockFace.UP, held, false);
        server.getPluginManager().callEvent(event);
    }

    private Block place(
            PlayerMock player,
            int x,
            int y,
            int z,
            Material material
    ) {
        Block block = world.getBlockAt(x, y, z);
        BlockState replaced = block.getState();
        block.setType(material, false);
        BlockPlaceEvent event = new BlockPlaceEvent(
                block,
                replaced,
                block.getRelative(BlockFace.DOWN),
                new ItemStack(material),
                player,
                true,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        assertFalse(event.isCancelled());
        return block;
    }

    private FakeCharge onlyCharge() {
        return launched.values().stream()
                .filter(handle -> handle.entity.isValid())
                .findFirst()
                .orElseThrow();
    }

    private void launchAndLandDynamite() {
        interact(Action.RIGHT_CLICK_AIR);
        FakeCharge charge = onlyCharge();
        charge.grounded = true;
        server.getScheduler().performTicks(1L);
    }

    private static PlayerDeathEvent death(PlayerMock player) {
        return new PlayerDeathEvent(
                player,
                DamageSource.builder(DamageType.GENERIC).build(),
                new ArrayList<>(),
                0,
                Component.empty(),
                false);
    }

    private static final class FakeCharge implements EngineerChargeLauncher.ChargeEntity {
        private final ArmorStand entity;
        private boolean grounded;
        private int begunFuseTicks;

        private FakeCharge(ArmorStand entity) {
            this.entity = entity;
        }

        @Override
        public Entity entity() {
            return entity;
        }

        @Override
        public boolean isOnGround() {
            return grounded;
        }

        @Override
        public void beginFuse(int fuseTicks) {
            begunFuseTicks = fuseTicks;
        }
    }

    private static final class RecordingDefense implements EngineerChargeDefense {
        private boolean highlight;
        private boolean defuseNonDynamite;
        private boolean sawNonDynamite;

        @Override
        public boolean highlightsEngineerCharge(Location location, TeamId chargeTeam) {
            return highlight;
        }

        @Override
        public boolean defusesEngineerCharge(
                Location location,
                TeamId chargeTeam,
                boolean dynamite
        ) {
            if (!dynamite) {
                sawNonDynamite = true;
            }
            return defuseNonDynamite && !dynamite;
        }
    }

    private record LocationSeed(double x, double y, double z) {
        private Location location(WorldMock world) {
            return new Location(world, x, y, z);
        }
    }
}
