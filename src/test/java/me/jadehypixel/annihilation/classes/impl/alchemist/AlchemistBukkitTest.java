package me.jadehypixel.annihilation.classes.impl.alchemist;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Item;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BrewingStartEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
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
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlchemistBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock player;
    private PlayerMock ally;
    private PlayerMock enemy;
    private AlchemistClass alchemist;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        player = addPlayer("AlchemistTester", 0.0D, TeamId.RED);
        ally = addPlayer("AllyTester", 2.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 4.0D, TeamId.BLUE);

        alchemist = new AlchemistClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(alchemist);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(5_000, Set.of(), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                NexusHealthService.empty());
        framework.players().select(player.getUniqueId(), OfficialClassIds.ALCHEMIST);
        framework.players().activateSelected(player.getUniqueId());
        framework.loadouts().apply(player, alchemist.loadout(), Map.of(), Color.RED);
        framework.phases().set(GamePhase.PHASE_1);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTaggedOfficialStarterItems() {
        ItemStack stand = player.getInventory().getItem(4);
        ItemStack tome = player.getInventory().getItem(5);

        assertEquals(Material.BREWING_STAND, stand.getType());
        assertEquals(AlchemistClass.BREWING_STAND,
                framework.itemTagger().identify(stand).orElseThrow());
        assertEquals(Material.ENCHANTED_BOOK, tome.getType());
        assertEquals(AlchemistClass.TOME,
                framework.itemTagger().identify(tome).orElseThrow());
    }

    @Test
    void rightClickOpensOneToThreeRewardsAndStartsNinetySecondCooldown() {
        PlayerInteractEvent first = tomeInteract(Action.RIGHT_CLICK_AIR);

        assertEquals(Event.Result.DENY, first.useItemInHand());
        long rewards = java.util.Arrays.stream(
                        player.getOpenInventory().getTopInventory().getContents())
                .filter(item -> item != null && !item.getType().isAir())
                .count();
        assertTrue(rewards >= 1 && rewards <= 3);
        assertEquals(1, framework.cooldowns().activeCount());

        tomeInteract(Action.RIGHT_CLICK_AIR);
        assertEquals(1, framework.cooldowns().activeCount());
    }

    @Test
    void leftClickOpensSixRecipeGuideEntriesWithoutUsingCooldown() {
        PlayerInteractEvent event = tomeInteract(Action.LEFT_CLICK_AIR);

        assertEquals(Event.Result.DENY, event.useItemInHand());
        long recipes = java.util.Arrays.stream(
                        player.getOpenInventory().getTopInventory().getContents())
                .filter(item -> item != null && item.getType() == Material.POTION)
                .count();
        assertEquals(6, recipes);
        assertEquals(0, framework.cooldowns().activeCount());
    }

    @Test
    void privateStandBrewsInHalfTimeAndEnemyClickReturnsItToOwner() {
        Block standBlock = world.getBlockAt(0, 64, 2);
        BlockState replaced = standBlock.getState();
        standBlock.setType(Material.BREWING_STAND);
        ItemStack standItem = player.getInventory().getItem(4);
        player.getInventory().setItem(4, null);
        BlockPlaceEvent place = new BlockPlaceEvent(
                standBlock,
                replaced,
                standBlock.getRelative(BlockFace.DOWN),
                standItem,
                player,
                true,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(place);

        assertFalse(place.isCancelled());
        assertEquals(1, alchemist.placedStandCount());
        BrewingStartEvent brew = new BrewingStartEvent(
                standBlock, new ItemStack(Material.NETHER_WART), 200);
        server.getPluginManager().callEvent(brew);
        // Modern vanilla recipes are 400 ticks; the private stand halves both progress values.
        assertEquals(200, brew.getRecipeBrewTime());
        assertEquals(200, brew.getBrewingTime());

        PlayerInteractEvent enemyClick = new PlayerInteractEvent(
                enemy,
                Action.LEFT_CLICK_BLOCK,
                null,
                standBlock,
                BlockFace.UP,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(enemyClick);

        assertEquals(Event.Result.DENY, enemyClick.useInteractedBlock());
        assertEquals(Material.AIR, standBlock.getType());
        assertEquals(0, alchemist.placedStandCount());
        assertTrue(java.util.Arrays.stream(player.getInventory().getContents())
                .anyMatch(item -> framework.itemTagger().is(
                        item, AlchemistClass.BREWING_STAND)));
    }

    @Test
    void fullCauldronConsumesDustedRecipeAndCreatesClassBoundEnhancedPotion() {
        Block cauldron = world.getBlockAt(0, 64, 3);
        cauldron.setType(Material.WATER_CAULDRON);
        Levelled water = (Levelled) cauldron.getBlockData();
        water.setLevel(water.getMaximumLevel());
        cauldron.setBlockData(water);

        ItemStack dustedSpeed = new ItemStack(Material.POTION);
        PotionMeta inputMeta = (PotionMeta) dustedSpeed.getItemMeta();
        inputMeta.setBasePotionType(PotionType.STRONG_SWIFTNESS);
        dustedSpeed.setItemMeta(inputMeta);
        Item potionEntity = world.dropItem(
                new Location(world, 0.5D, 64.8D, 3.5D), dustedSpeed);
        Item sugarEntity = world.dropItem(
                new Location(world, 0.5D, 64.8D, 3.5D),
                new ItemStack(Material.SUGAR));

        PlayerInteractEvent brew = new PlayerInteractEvent(
                player,
                Action.RIGHT_CLICK_BLOCK,
                null,
                cauldron,
                BlockFace.UP,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(brew);

        assertEquals(Event.Result.DENY, brew.useInteractedBlock());
        assertFalse(potionEntity.isValid());
        assertFalse(sugarEntity.isValid());
        assertEquals(water.getMaximumLevel() - 1,
                ((Levelled) cauldron.getBlockData()).getLevel());
        ItemStack enhanced = java.util.Arrays.stream(player.getInventory().getContents())
                .filter(item -> AlchemistPotionRecipe.fromItemId(
                        framework.itemTagger().identify(item).orElse(null)).isPresent())
                .findFirst()
                .orElse(null);
        assertNotNull(enhanced);
        PotionMeta outputMeta = (PotionMeta) enhanced.getItemMeta();
        assertEquals(2, outputMeta.getCustomEffects().getFirst().getAmplifier());
        assertEquals(1_600, outputMeta.getCustomEffects().getFirst().getDuration());

        framework.players().activate(player.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertTrue(java.util.Arrays.stream(player.getInventory().getContents())
                .noneMatch(item -> AlchemistPotionRecipe.fromItemId(
                        framework.itemTagger().identify(item).orElse(null)).isPresent()));
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock added = server.addPlayer(name);
        added.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(added.getUniqueId(), team);
        return added;
    }

    private PlayerInteractEvent tomeInteract(Action action) {
        PlayerInteractEvent event = new PlayerInteractEvent(
                player,
                action,
                player.getInventory().getItem(5),
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }
}
