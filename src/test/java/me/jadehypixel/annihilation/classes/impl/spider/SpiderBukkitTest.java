package me.jadehypixel.annihilation.classes.impl.spider;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Snowball;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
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

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpiderBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;
    private SpiderClass spider;
    private ClassFramework framework;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        player = server.addPlayer("SpiderTester");
        player.teleport(new Location(world, 0.5D, 64.0D, 0.5D, 0.0F, 0.0F));
        spider = new SpiderClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(spider);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.SPIDER), Set.of(), false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.of(TeamId.RED));
        framework.players().select(player.getUniqueId(), OfficialClassIds.SPIDER);
        framework.players().activateSelected(player.getUniqueId());
        framework.loadouts().apply(player, spider.loadout(), Map.of(), Color.RED);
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
        assertEquals(Material.WOODEN_SWORD, player.getInventory().getItem(0).getType());
        assertEquals(Material.WOODEN_SHOVEL, player.getInventory().getItem(3).getType());
        assertEquals(SpiderClass.WALL_CLIMB, framework.itemTagger().identify(
                player.getInventory().getItem(4)).orElseThrow());
        assertEquals(Material.VINE, player.getInventory().getItem(4).getType());
        assertEquals(SpiderClass.WEB, framework.itemTagger().identify(
                player.getInventory().getItem(5)).orElseThrow());
        assertEquals(5, player.getInventory().getItem(5).getAmount());
    }

    @Test
    void wallClimbCreatesAttachedSilentVinesAndLeavesATenSecondTrail() {
        for (int x = -2; x <= 2; x++) {
            for (int y = 64; y <= 66; y++) {
                world.getBlockAt(x, y, 1).setType(Material.STONE, false);
            }
        }
        interact(Action.RIGHT_CLICK_AIR, 4);

        assertTrue(spider.wallClimbEnabled(player.getUniqueId()));
        Block vineBlock = world.getBlockAt(0, 64, 0);
        assertEquals(Material.VINE, vineBlock.getType());
        assertTrue(((MultipleFacing) vineBlock.getBlockData()).hasFace(BlockFace.SOUTH));
        assertTrue(spider.temporaryVineCount() >= 9);

        interact(Action.RIGHT_CLICK_AIR, 4);
        assertFalse(spider.wallClimbEnabled(player.getUniqueId()));
        server.getScheduler().performTicks(195L);
        assertEquals(Material.VINE, vineBlock.getType());
        server.getScheduler().performTicks(10L);
        assertEquals(Material.AIR, vineBlock.getType());
    }

    @Test
    void leftClickPlacesBehindPyramidThenReturnsTheWebAfterTwentySeconds() {
        createGround(-5, 5, -8, 4);

        interact(Action.LEFT_CLICK_AIR, 5);

        assertEquals(1, spider.activeWebCount(player.getUniqueId()));
        assertEquals(10, spider.deployedWebBlockCount());
        assertEquals(Material.COBWEB, world.getBlockAt(0, 64, -2).getType());
        assertEquals(Material.COBWEB, world.getBlockAt(0, 65, -2).getType());
        assertEquals(4, taggedWebCount());

        server.getScheduler().performTicks(399L);
        assertEquals(Material.COBWEB, world.getBlockAt(0, 64, -2).getType());
        server.getScheduler().performTicks(1L);
        assertEquals(0, spider.activeWebCount(player.getUniqueId()));
        assertEquals(0, spider.deployedWebBlockCount());
        assertEquals(Material.AIR, world.getBlockAt(0, 64, -2).getType());
        assertEquals(5, taggedWebCount());
    }

    @Test
    void rejectedWebPlacementKeepsTheOriginalStackIntact() {
        interact(Action.LEFT_CLICK_AIR, 5);

        assertEquals(0, spider.activeWebCount(
                player.getUniqueId()));
        List<ItemStack> webStacks = Arrays.stream(
                        player.getInventory().getContents())
                .filter(Objects::nonNull)
                .filter(item -> framework.itemTagger().is(
                        item, SpiderClass.WEB))
                .toList();
        assertEquals(1, webStacks.size());
        assertEquals(5, webStacks.getFirst().getAmount());
    }

    @Test
    void generatedWebsCannotBeHarvestedAndClassChangeRemovesTheWholePyramid() {
        createGround(-5, 5, -8, 4);
        interact(Action.LEFT_CLICK_AIR, 5);
        Block web = world.getBlockAt(0, 64, -2);
        BlockBreakEvent breakEvent = new BlockBreakEvent(web, player);

        server.getPluginManager().callEvent(breakEvent);

        assertFalse(breakEvent.isDropItems());
        assertEquals(9, spider.deployedWebBlockCount());
        web.setType(Material.AIR, false);

        framework.players().activate(player.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertEquals(0, spider.activeWebCount(player.getUniqueId()));
        assertEquals(0, spider.deployedWebBlockCount());
        assertEquals(Material.AIR, world.getBlockAt(0, 65, -2).getType());
    }

    @Test
    void rightClickUsesSnowballAndSideHitCreatesSurfaceOrientedPyramid() {
        Block wall = world.getBlockAt(3, 66, 0);
        wall.setType(Material.STONE, false);
        interact(Action.RIGHT_CLICK_AIR, 5);
        Snowball projectile = latestSnowball();

        assertEquals(1, spider.trackedWebProjectileCount());
        server.getPluginManager().callEvent(
                new ProjectileHitEvent(projectile, null, wall, BlockFace.WEST));

        assertEquals(0, spider.trackedWebProjectileCount());
        assertEquals(10, spider.deployedWebBlockCount());
        assertEquals(Material.COBWEB, world.getBlockAt(2, 66, 0).getType());
        assertEquals(Material.COBWEB, world.getBlockAt(1, 66, 0).getType());
    }

    @Test
    void webThrowsHaveAFourSecondGate() {
        for (int shot = 0; shot < 5; shot++) {
            interact(Action.RIGHT_CLICK_AIR, 5);
        }

        assertEquals(1, spider.activeWebCount(player.getUniqueId()));
        assertEquals(1, spider.trackedWebProjectileCount());
        assertEquals(4, taggedWebCount());
    }

    @Test
    void landingGraceOnlyInterceptsActuallyFatalFalls() {
        player.setHealth(20.0D);
        player.setAbsorptionAmount(4.0D);
        EntityDamageEvent nonFatal = fallDamage(23.99D);
        server.getPluginManager().callEvent(nonFatal);
        assertFalse(nonFatal.isCancelled());

        EntityDamageEvent fatal = fallDamage(24.0D);
        server.getPluginManager().callEvent(fatal);

        assertTrue(fatal.isCancelled());
        assertEquals(2.0D, player.getHealth());
        assertEquals(4.0D, player.getAbsorptionAmount());
        PotionEffect absorption = player.getPotionEffect(PotionEffectType.ABSORPTION);
        PotionEffect regeneration = player.getPotionEffect(PotionEffectType.REGENERATION);
        assertNotNull(absorption);
        assertNotNull(regeneration);
        assertEquals(200, absorption.getDuration());
        assertEquals(400, regeneration.getDuration());
        assertEquals(0, absorption.getAmplifier());
        assertEquals(0, regeneration.getAmplifier());
    }

    private PlayerInteractEvent interact(Action action, int slot) {
        player.getInventory().setHeldItemSlot(slot);
        ItemStack item = player.getInventory().getItemInMainHand();
        PlayerInteractEvent event = new PlayerInteractEvent(
                player,
                action,
                item,
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private Snowball latestSnowball() {
        return Objects.requireNonNull(spider.firstTrackedWebProjectile());
    }

    private int taggedWebCount() {
        return Arrays.stream(player.getInventory().getContents())
                .filter(Objects::nonNull)
                .filter(item -> framework.itemTagger().is(item, SpiderClass.WEB))
                .mapToInt(ItemStack::getAmount)
                .sum();
    }

    private void createGround(int minimumX, int maximumX, int minimumZ, int maximumZ) {
        for (int x = minimumX; x <= maximumX; x++) {
            for (int z = minimumZ; z <= maximumZ; z++) {
                world.getBlockAt(x, 63, z).setType(Material.STONE, false);
            }
        }
    }

    private EntityDamageEvent fallDamage(double amount) {
        return new EntityDamageEvent(
                player,
                EntityDamageEvent.DamageCause.FALL,
                DamageSource.builder(DamageType.FALL).build(),
                amount);
    }
}
