package me.jadehypixel.annihilation.classes.impl.farmer;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Item;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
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

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FarmerBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock owner;
    private PlayerMock ally;
    private PlayerMock enemy;
    private FarmerClass farmer;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        plugin.getConfig().set("classes.farmer.harvest.useful-drop-chance", 1.0D);
        plugin.getConfig().set("classes.farmer.harvest.apple-drop-chance", 1.0D);
        plugin.getConfig().set("classes.farmer.tall-grass.drop-chance", 1.0D);
        plugin.getConfig().set("classes.farmer.food.bonus-chance", 1.0D);
        world = server.addSimpleWorld("world");
        owner = addPlayer("FarmerOwner", 0.0D, TeamId.RED);
        ally = addPlayer("FarmerAlly", 6.0D, TeamId.RED);
        enemy = addPlayer("FarmerEnemy", 8.0D, TeamId.BLUE);
        farmer = new FarmerClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(farmer);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.FARMER), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                NexusHealthService.empty());
        activate(owner, OfficialClassIds.FARMER);
        activate(ally, OfficialClassIds.CIVILIAN);
        activate(enemy, OfficialClassIds.CIVILIAN);
        framework.loadouts().apply(owner, farmer.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesFullCurrentStarterInventoryIncludingChangelogChest() {
        assertEquals(Material.WOODEN_SHOVEL, owner.getInventory().getItem(3).getType());
        assertEquals(FarmerClass.FAMINE,
                framework.itemTagger().identify(owner.getInventory().getItem(4)).orElseThrow());
        assertEquals(FarmerClass.FEAST,
                framework.itemTagger().identify(owner.getInventory().getItem(5)).orElseThrow());
        assertEquals(Material.STONE_HOE, owner.getInventory().getItem(6).getType());
        assertEquals(Material.BONE_MEAL, owner.getInventory().getItem(7).getType());
        assertEquals(15, owner.getInventory().getItem(7).getAmount());
        assertEquals(Material.CHEST, owner.getInventory().getItem(9).getType());
    }

    @Test
    void feastFillsOnlyNearbyAlliesAndCuresHunger() {
        owner.setFoodLevel(2);
        owner.setSaturation(0.0F);
        ally.setFoodLevel(4);
        ally.setSaturation(1.0F);
        ally.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER, 200, 2));
        enemy.setFoodLevel(6);

        assertTrue(farmer.activateFeast(owner));

        assertEquals(20, owner.getFoodLevel());
        assertEquals(4.0F, owner.getSaturation());
        assertEquals(20, ally.getFoodLevel());
        assertEquals(4.0F, ally.getSaturation());
        assertFalse(ally.hasPotionEffect(PotionEffectType.HUNGER));
        assertEquals(6, enemy.getFoodLevel());
        assertFalse(farmer.activateFeast(owner));
    }

    @Test
    void famineRemovesNineFoodPointsEvenlyOverNineSeconds() {
        enemy.setFoodLevel(20);

        assertTrue(farmer.activateFamine(owner));

        assertFalse(ally.hasPotionEffect(PotionEffectType.HUNGER));
        assertEquals(1, farmer.famineVictimCount());

        server.getScheduler().performTicks(20L);
        assertEquals(19, enemy.getFoodLevel());
        server.getScheduler().performTicks(159L);
        assertEquals(12, enemy.getFoodLevel());
        server.getScheduler().performTicks(1L);
        assertEquals(11, enemy.getFoodLevel());
        assertEquals(0, farmer.famineVictimCount());
        assertFalse(farmer.activateFamine(owner));
    }

    @Test
    void matureHarvestReplantsAndProtectsCropWithAllIndependentRewards() {
        Block crop = matureCrop(0, Material.WHEAT);

        BlockBreakEvent harvest = new BlockBreakEvent(crop, owner);
        server.getPluginManager().callEvent(harvest);
        assertFalse(harvest.isCancelled());
        server.getScheduler().performTicks(1L);

        assertEquals(Material.WHEAT, crop.getType());
        assertEquals(0, ((Ageable) crop.getBlockData()).getAge());
        assertEquals(1, farmer.protectedCropCount());
        for (Material reward : FarmerDropTable.usefulDrops()) {
            assertTrue(droppedCount(reward) >= 1,
                    () -> "Missing Farmer ground reward " + reward);
        }
        assertTrue(droppedCount(Material.APPLE) >= 1);

        BlockBreakEvent teammateBreak = new BlockBreakEvent(crop, ally);
        server.getPluginManager().callEvent(teammateBreak);
        assertTrue(teammateBreak.isCancelled());
        assertEquals(1, farmer.protectedCropCount());

        BlockBreakEvent enemyBreak = new BlockBreakEvent(crop, enemy);
        server.getPluginManager().callEvent(enemyBreak);
        assertFalse(enemyBreak.isCancelled());
        assertEquals(0, farmer.protectedCropCount());
    }

    @Test
    void immatureUnclaimedCropDoesNotCreateRewardsOrProtectedFarm() {
        Block crop = world.getBlockAt(2, 64, 0);
        crop.setType(Material.CARROTS, false);
        Ageable data = (Ageable) crop.getBlockData();
        data.setAge(1);
        crop.setBlockData(data, false);
        int applesBefore = count(Material.APPLE);

        BlockBreakEvent immatureBreak = new BlockBreakEvent(crop, owner);
        immatureBreak.setExpToDrop(4);
        server.getPluginManager().callEvent(immatureBreak);
        server.getScheduler().performTicks(1L);

        assertTrue(immatureBreak.isCancelled());
        assertFalse(immatureBreak.isDropItems());
        assertEquals(0, immatureBreak.getExpToDrop());
        assertEquals(Material.CARROTS, crop.getType());
        assertEquals(1, ((Ageable) crop.getBlockData()).getAge());
        assertEquals(0, farmer.protectedCropCount());
        assertEquals(applesBefore, count(Material.APPLE));
    }

    @Test
    void tallGrassAndEatingPassivesUseDocumentedRewardFamilies() {
        Block grass = world.getBlockAt(3, 64, 0);
        grass.setType(Material.SHORT_GRASS, false);
        int rootsBefore = droppedCount(Material.WHEAT_SEEDS)
                + droppedCount(Material.CARROT) + droppedCount(Material.POTATO);
        server.getPluginManager().callEvent(new BlockBreakEvent(grass, owner));
        assertEquals(rootsBefore + 1,
                droppedCount(Material.WHEAT_SEEDS) + droppedCount(Material.CARROT) + droppedCount(Material.POTATO));

        owner.setHealth(10.0D);
        owner.setFoodLevel(10);
        owner.setSaturation(0.0F);
        server.getPluginManager().callEvent(new PlayerItemConsumeEvent(
                owner, new ItemStack(Material.BREAD), EquipmentSlot.HAND));
        server.getScheduler().performTicks(1L);
        assertEquals(12.0D, owner.getHealth());
        assertEquals(2.0F, owner.getSaturation());
    }

    private Block matureCrop(int x, Material material) {
        Block block = world.getBlockAt(x, 64, 0);
        block.setType(material, false);
        Ageable data = (Ageable) block.getBlockData();
        data.setAge(data.getMaximumAge());
        block.setBlockData(data, false);
        return block;
    }

    private int count(Material material) {
        return java.util.Arrays.stream(owner.getInventory().getStorageContents())
                .filter(item -> item != null && item.getType() == material)
                .mapToInt(ItemStack::getAmount)
                .sum();
    }

    private int droppedCount(Material material) {
        return world.getEntitiesByClass(Item.class).stream()
                .map(Item::getItemStack)
                .filter(item -> item.getType() == material)
                .mapToInt(ItemStack::getAmount)
                .sum();
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private void activate(PlayerMock player, me.jadehypixel.annihilation.classes.ClassId id) {
        framework.players().select(player.getUniqueId(), id);
        framework.players().activateSelected(player.getUniqueId());
    }
}
