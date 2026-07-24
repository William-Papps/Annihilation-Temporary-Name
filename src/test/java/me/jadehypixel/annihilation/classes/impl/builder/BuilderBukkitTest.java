package me.jadehypixel.annihilation.classes.impl.builder;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.nexus.NexusHealthService;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.event.Event;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Disabled;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuilderBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock owner;
    private PlayerMock ally;
    private PlayerMock enemy;
    private BuilderClass builder;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        plugin.getConfig().set(
                "classes.builder.resource-drop.delaying-block-chance", 1.0D);
        plugin.getConfig().set("classes.builder.cache.capacity", 21);
        world = server.addSimpleWorld("world");
        owner = addPlayer("BuilderOwner", 0.0D, TeamId.RED);
        ally = addPlayer("BuilderAlly", 2.0D, TeamId.RED);
        enemy = addPlayer("BuilderEnemy", 4.0D, TeamId.BLUE);
        builder = new BuilderClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(builder);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.BUILDER), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                NexusHealthService.empty());
        activate(owner, OfficialClassIds.BUILDER);
        activate(ally, OfficialClassIds.CIVILIAN);
        activate(enemy, OfficialClassIds.CIVILIAN);
        framework.loadouts().apply(owner, builder.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesFullCurrentStarterLoadoutWithoutStarterDelayingBlocks() {
        assertEquals(Material.WOODEN_SHOVEL, owner.getInventory().getItem(3).getType());
        assertEquals(BuilderClass.RESOURCE_DROP,
                framework.itemTagger().identify(owner.getInventory().getItem(4)).orElseThrow());
        assertEquals(Material.BOOK, owner.getInventory().getItem(4).getType());
        assertNull(owner.getInventory().getItem(5));
        assertEquals(0, taggedCount(owner, BuilderClass.DELAYING_BLOCK));
    }

    @Test
    void resourceDropCreatesTakeOnlyPackageWithRareBlockAndCooldown() {
        assertTrue(builder.openResourceDrop(owner));

        Inventory packageInventory = owner.getOpenInventory().getTopInventory();
        ItemStack delayingBlock = java.util.Arrays.stream(packageInventory.getContents())
                .filter(item -> framework.itemTagger().is(item, BuilderClass.DELAYING_BLOCK))
                .findFirst()
                .orElseThrow();
        assertEquals(Material.SEA_LANTERN, delayingBlock.getType());
        assertFalse(builder.openResourceDrop(owner));

        owner.closeInventory();
        assertTrue(java.util.Arrays.stream(packageInventory.getContents())
                .allMatch(item -> item == null || item.getType().isAir()));
    }

    @Test
    void placementPassiveAwardsTwoExperienceOnlyOnceInsideCooldown() {
        fireOrdinaryPlacement(0);
        assertEquals(2, owner.getTotalExperience());

        fireOrdinaryPlacement(1);
        assertEquals(2, owner.getTotalExperience());

        framework.players().activate(owner.getUniqueId(), OfficialClassIds.CIVILIAN);
        fireOrdinaryPlacement(2);
        assertEquals(2, owner.getTotalExperience());
    }

    @Test
    @Disabled("Replication Cache was intentionally removed from Builder")
    void cacheReplicatesWithdrawsAndDefersReturnUntilBuilderIsActive() {
        Block cache = placeTagged(
                owner, BuilderClass.REPLICATION_CACHE, Material.COMPOSTER, 0, 5);
        assertEquals(1, builder.cacheCount());
        assertEquals(0, taggedCount(owner, BuilderClass.REPLICATION_CACHE));

        owner.getInventory().setItemInMainHand(new ItemStack(Material.RED_WOOL, 2));
        interact(owner, Action.LEFT_CLICK_BLOCK, cache);
        assertEquals(Material.RED_WOOL, builder.cacheMaterial(owner.getUniqueId()));
        assertEquals(1, builder.cacheStored(owner.getUniqueId()));
        assertEquals(1, owner.getInventory().getItemInMainHand().getAmount());

        server.getScheduler().performTicks(60L);
        assertEquals(11, builder.cacheStored(owner.getUniqueId()));
        interact(owner, Action.RIGHT_CLICK_BLOCK, cache);
        assertEquals(0, builder.cacheStored(owner.getUniqueId()));
        assertEquals(12, amount(owner, Material.RED_WOOL));

        framework.players().deactivate(owner.getUniqueId(), UnequipReason.DEATH);
        BlockBreakEvent enemyBreak = new BlockBreakEvent(cache, enemy);
        server.getPluginManager().callEvent(enemyBreak);
        assertTrue(enemyBreak.isCancelled());
        assertEquals(Material.AIR, cache.getType());
        assertEquals(0, builder.cacheCount());
        assertEquals(0, taggedCount(owner, BuilderClass.REPLICATION_CACHE));

        framework.players().activate(owner.getUniqueId(), OfficialClassIds.BUILDER);
        server.getScheduler().performTicks(1L);
        assertEquals(1, taggedCount(owner, BuilderClass.REPLICATION_CACHE));
    }

    @Test
    void delayingBlockPersistsAcrossClassChangeAndAppliesPublishedField() {
        ItemStack delayingBlock = claimDelayingBlock();
        owner.getInventory().setItem(6, delayingBlock);
        Block field = placeTagged(
                owner, BuilderClass.DELAYING_BLOCK, Material.SEA_LANTERN, 10, 5);
        assertEquals(1, builder.delayingBlockCount());
        Location chargeLocation = field.getLocation().clone().add(4.0D, 0.0D, 0.0D);
        assertTrue(builder.highlightsEngineerCharge(chargeLocation, TeamId.BLUE));
        assertTrue(builder.defusesEngineerCharge(
                chargeLocation, TeamId.BLUE, false));
        assertFalse(builder.defusesEngineerCharge(
                chargeLocation, TeamId.BLUE, true));
        assertFalse(builder.highlightsEngineerCharge(chargeLocation, TeamId.RED));
        assertFalse(builder.defusesEngineerCharge(
                chargeLocation, TeamId.RED, false));

        Block protectedBlock = world.getBlockAt(11, 64, 5);
        protectedBlock.setType(Material.STONE, false);
        BlockBreakEvent protectedBreak = new BlockBreakEvent(protectedBlock, enemy);
        server.getPluginManager().callEvent(protectedBreak);
        assertFalse(protectedBreak.isCancelled());
        PotionEffect fatigue = enemy.getPotionEffect(PotionEffectType.MINING_FATIGUE);
        assertNotNull(fatigue);
        assertEquals(1, fatigue.getAmplifier());
        assertEquals(160, fatigue.getDuration());

        PlayerInteractEvent radiusView = interact(ally, Action.RIGHT_CLICK_BLOCK, field);
        assertEquals(Event.Result.DENY, radiusView.useInteractedBlock());
        framework.players().activate(owner.getUniqueId(), OfficialClassIds.CIVILIAN);
        assertEquals(Material.SEA_LANTERN, field.getType());
        assertEquals(1, builder.delayingBlockCount());

        BlockBreakEvent friendlyBreak = new BlockBreakEvent(field, ally);
        server.getPluginManager().callEvent(friendlyBreak);
        assertTrue(friendlyBreak.isCancelled());
        assertEquals(Material.AIR, field.getType());
        assertEquals(0, builder.delayingBlockCount());
        assertEquals(1, taggedCount(owner, BuilderClass.DELAYING_BLOCK));
    }

    @Test
    @Disabled("Replication Cache was intentionally removed from Builder")
    void cacheAndDelayingBlockRestoreTheirOriginalBlocksAtRoundEnd() {
        Block cache = placeTagged(
                owner, BuilderClass.REPLICATION_CACHE, Material.COMPOSTER, 0, 7);
        owner.getInventory().setItem(6, claimDelayingBlock());
        Block delaying = placeTagged(
                owner, BuilderClass.DELAYING_BLOCK, Material.SEA_LANTERN, 10, 7);

        framework.endRound();

        assertEquals(Material.AIR, cache.getType());
        assertEquals(Material.AIR, delaying.getType());
        assertEquals(0, builder.cacheCount());
        assertEquals(0, builder.delayingBlockCount());
    }

    private ItemStack claimDelayingBlock() {
        assertTrue(builder.openResourceDrop(owner));
        ItemStack item = java.util.Arrays.stream(
                        owner.getOpenInventory().getTopInventory().getContents())
                .filter(candidate -> framework.itemTagger().is(
                        candidate, BuilderClass.DELAYING_BLOCK))
                .findFirst()
                .orElseThrow()
                .clone();
        owner.closeInventory();
        return item;
    }

    private Block placeTagged(
            PlayerMock player,
            ClassItemId itemId,
            Material material,
            int x,
            int z
    ) {
        ItemStack item = taggedItem(player, itemId);
        Block block = world.getBlockAt(x, 64, z);
        BlockState replaced = block.getState();
        block.setType(material, false);
        BlockPlaceEvent event = new BlockPlaceEvent(
                block,
                replaced,
                block.getRelative(BlockFace.DOWN),
                item,
                player,
                true,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        assertFalse(event.isCancelled());
        consumeTagged(player, itemId);
        return block;
    }

    private void fireOrdinaryPlacement(int x) {
        Block block = world.getBlockAt(x, 64, 9);
        BlockState replaced = block.getState();
        block.setType(Material.COBBLESTONE, false);
        server.getPluginManager().callEvent(new BlockPlaceEvent(
                block,
                replaced,
                block.getRelative(BlockFace.DOWN),
                new ItemStack(Material.COBBLESTONE),
                owner,
                true,
                EquipmentSlot.HAND));
    }

    private PlayerInteractEvent interact(PlayerMock player, Action action, Block block) {
        PlayerInteractEvent event = new PlayerInteractEvent(
                player,
                action,
                player.getInventory().getItemInMainHand(),
                block,
                BlockFace.UP,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private ItemStack taggedItem(PlayerMock player, ClassItemId itemId) {
        return java.util.Arrays.stream(player.getInventory().getStorageContents())
                .filter(item -> framework.itemTagger().is(item, itemId))
                .findFirst()
                .orElseThrow();
    }

    private void consumeTagged(PlayerMock player, ClassItemId itemId) {
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (!framework.itemTagger().is(item, itemId)) {
                continue;
            }
            if (item.getAmount() == 1) {
                player.getInventory().setItem(slot, null);
            } else {
                item.setAmount(item.getAmount() - 1);
            }
            return;
        }
        throw new AssertionError("Missing tagged item " + itemId);
    }

    private int taggedCount(PlayerMock player, ClassItemId itemId) {
        return java.util.Arrays.stream(player.getInventory().getStorageContents())
                .filter(item -> framework.itemTagger().is(item, itemId))
                .mapToInt(ItemStack::getAmount)
                .sum();
    }

    private static int amount(PlayerMock player, Material material) {
        return java.util.Arrays.stream(player.getInventory().getStorageContents())
                .filter(item -> item != null && item.getType() == material)
                .mapToInt(ItemStack::getAmount)
                .sum();
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private void activate(PlayerMock player, ClassId classId) {
        framework.players().select(player.getUniqueId(), classId);
        framework.players().activateSelected(player.getUniqueId());
    }
}
