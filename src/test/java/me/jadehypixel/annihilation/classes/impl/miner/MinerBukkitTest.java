package me.jadehypixel.annihilation.classes.impl.miner;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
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

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinerBukkitTest {
    private ServerMock server;
    private PlayerMock player;
    private MinerClass miner;
    private ClassFramework framework;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        WorldMock world = server.addSimpleWorld("world");
        player = server.addPlayer("MinerTester");
        player.teleport(new Location(world, 0.0D, 64.0D, 0.0D));

        plugin.getConfig().set("classes.miner.passive-double-chance", 1.0D);
        plugin.getConfig().set("classes.miner.gold-rush.triple-chance", 1.0D);
        plugin.getConfig().set("classes.miner.gold-rush.bonus-coal-chance", 1.0D);
        plugin.getConfig().set("classes.miner.gold-rush.duration-seconds", 10);
        plugin.getConfig().set("classes.miner.gold-rush.cooldown-seconds", 60);
        plugin.getConfig().set("classes.miner.blast-furnace.resource-interval", 16);

        miner = new MinerClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(miner);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(250, Set.of(), Set.of(), false),
                NexusTargetProvider.empty(),
                ignored -> {
                });
        framework.players().select(player.getUniqueId(), OfficialClassIds.MINER);
        framework.players().activateSelected(player.getUniqueId());
        framework.loadouts().apply(player, miner.loadout(), Map.of(), Color.BLUE);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesNamedEnchantedPickaxeAndTaggedGoldRush() {
        ItemStack pickaxe = player.getInventory().getItem(1);
        assertEquals(Material.STONE_PICKAXE, pickaxe.getType());
        assertEquals(1, pickaxe.getEnchantmentLevel(Enchantment.EFFICIENCY));
        assertEquals(1, pickaxe.getEnchantmentLevel(Enchantment.UNBREAKING));
        assertEquals(
                OfficialClassIds.MINER,
                framework.itemTagger().identify(pickaxe).orElseThrow().classId());

        ItemStack goldRush = player.getInventory().getItem(4);
        assertEquals(Material.GOLD_NUGGET, goldRush.getType());
        assertEquals(MinerClass.GOLD_RUSH,
                framework.itemTagger().identify(goldRush).orElseThrow());
    }

    @Test
    void passiveYieldAndBlastFurnacesUseResourcesReceivedRatherThanBlocks() {
        award(Material.IRON_ORE, Material.RAW_IRON);
        assertEquals(2, count(Material.RAW_IRON));
        assertEquals(1, count(Material.BLAST_FURNACE));

        for (int block = 0; block < 7; block++) {
            award(Material.IRON_ORE, Material.RAW_IRON);
        }
        assertEquals(16, count(Material.RAW_IRON));
        assertEquals(2, count(Material.BLAST_FURNACE));

        award(Material.REDSTONE_ORE, Material.REDSTONE);
        assertEquals(1, count(Material.REDSTONE));
        assertEquals(2, count(Material.BLAST_FURNACE));
    }

    @Test
    void goldRushRightClickGuaranteesDoubleThenRollsTripleAndCoal() {
        ItemStack goldRush = player.getInventory().getItem(4);
        PlayerInteractEvent event = interact(goldRush);
        server.getPluginManager().callEvent(event);
        assertEquals(Event.Result.DENY, event.useItemInHand());

        award(Material.IRON_ORE, Material.RAW_IRON);
        assertEquals(3, count(Material.RAW_IRON));
        assertEquals(1, count(Material.COAL));

        server.getScheduler().performTicks(200L);
        award(Material.IRON_ORE, Material.RAW_IRON);
        assertEquals(5, count(Material.RAW_IRON));
        assertEquals(1, count(Material.COAL));

        server.getPluginManager().callEvent(interact(goldRush));
        assertTrue(framework.cooldowns().activeCount() > 0);
    }

    @Test
    void progressSurvivesClassChangesButResetsAtTheRoundBoundary() {
        award(Material.IRON_ORE, Material.RAW_IRON);
        assertEquals(1, count(Material.BLAST_FURNACE));

        framework.players().activate(player.getUniqueId(), OfficialClassIds.CIVILIAN);
        framework.players().activate(player.getUniqueId(), OfficialClassIds.MINER);
        for (int block = 0; block < 7; block++) {
            award(Material.IRON_ORE, Material.RAW_IRON);
        }
        assertEquals(2, count(Material.BLAST_FURNACE));

        framework.endRound();
        framework.players().activate(player.getUniqueId(), OfficialClassIds.MINER);
        award(Material.IRON_ORE, Material.RAW_IRON);
        assertEquals(3, count(Material.BLAST_FURNACE));
    }

    private void award(Material source, Material reward) {
        framework.oreRewards().award(player, source, reward, 1);
    }

    private int count(Material material) {
        return player.getInventory().all(material).values().stream()
                .mapToInt(ItemStack::getAmount)
                .sum();
    }

    private PlayerInteractEvent interact(ItemStack item) {
        return new PlayerInteractEvent(
                player,
                Action.RIGHT_CLICK_AIR,
                item,
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND);
    }
}
