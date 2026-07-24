package me.jadehypixel.annihilation.classes.impl.tinkerer;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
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
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

class TinkererBukkitTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock owner;
    private PlayerMock ally;
    private PlayerMock enemy;
    private TinkererClass tinkerer;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        owner = addPlayer("TinkererOwner", 0.0D, TeamId.RED);
        ally = addPlayer("TinkererAlly", 2.0D, TeamId.RED);
        enemy = addPlayer("TinkererEnemy", 4.0D, TeamId.BLUE);
        tinkerer = new TinkererClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(tinkerer);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.TINKERER), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                NexusHealthService.empty());
        framework.players().select(owner.getUniqueId(), OfficialClassIds.TINKERER);
        framework.players().activateSelected(owner.getUniqueId());
        framework.loadouts().apply(owner, tinkerer.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesCurrentTaggedStarterLoadout() {
        assertEquals(Material.STONE_SWORD, owner.getInventory().getItem(0).getType());
        assertEquals(Material.WOODEN_PICKAXE, owner.getInventory().getItem(1).getType());
        assertEquals(Material.REDSTONE_BLOCK, owner.getInventory().getItem(4).getType());
        assertEquals(Material.COAL_BLOCK, owner.getInventory().getItem(5).getType());
        ItemStack books = owner.getInventory().getItem(6);
        assertEquals(10, books.getAmount());
        assertEquals(TinkererClass.BOOKS,
                framework.itemTagger().identify(books).orElseThrow());
    }

    @Test
    void allyGetsFortyFiveSecondBuffAndOwnerXpOnlyForNewEffect() {
        Block base = placePad(0, Material.REDSTONE_BLOCK);
        Block plate = base.getRelative(BlockFace.UP);

        step(ally, plate);

        PotionEffect speed = ally.getPotionEffect(PotionEffectType.SPEED);
        assertEquals(0, speed.getAmplifier());
        assertEquals(900, speed.getDuration());
        assertEquals(1, owner.getTotalExperience());

        step(ally, plate);
        assertEquals(1, owner.getTotalExperience());
        step(enemy, plate);
        assertFalse(enemy.hasPotionEffect(PotionEffectType.SPEED));
    }

    @Test
    void strongerPadOverwritesLevelOneButLevelOneCannotOverwriteLevelTwo() {
        Block diamond = placePad(0, Material.DIAMOND_BLOCK);
        ally.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 800, 0));
        step(ally, diamond.getRelative(BlockFace.UP));
        assertEquals(1, ally.getPotionEffect(PotionEffectType.SPEED).getAmplifier());
        assertEquals(400, ally.getPotionEffect(PotionEffectType.SPEED).getDuration());

        Block redstone = placePad(3, Material.REDSTONE_BLOCK);
        step(ally, redstone.getRelative(BlockFace.UP));
        assertEquals(1, ally.getPotionEffect(PotionEffectType.SPEED).getAmplifier());
        assertEquals(400, ally.getPotionEffect(PotionEffectType.SPEED).getDuration());
    }

    @Test
    void friendlyBreakReturnsFullBlockAndEnemyBreakSplitsComponents() {
        Block diamond = placePad(0, Material.DIAMOND_BLOCK);
        server.getPluginManager().callEvent(new BlockBreakEvent(diamond, ally));
        assertEquals(Material.AIR, diamond.getType());
        assertEquals(Material.AIR, diamond.getRelative(BlockFace.UP).getType());
        assertEquals(1, amount(owner, Material.DIAMOND_BLOCK));

        Block gold = placePad(3, Material.GOLD_BLOCK);
        server.getPluginManager().callEvent(new BlockBreakEvent(
                gold.getRelative(BlockFace.UP), enemy));
        assertEquals(4, amount(owner, Material.GOLD_INGOT));
        assertEquals(4, amount(enemy, Material.GOLD_INGOT));
        assertEquals(0, tinkerer.padCount());
    }

    @Test
    void padsPersistThroughDeathButRestoreAtRoundEnd() {
        Block base = placePad(0, Material.COAL_BLOCK);

        framework.players().deactivate(owner.getUniqueId(), UnequipReason.DEATH);
        assertEquals(Material.COAL_BLOCK, base.getType());
        assertEquals(Material.STONE_PRESSURE_PLATE,
                base.getRelative(BlockFace.UP).getType());
        assertEquals(1, tinkerer.padCount());

        framework.endRound();
        assertEquals(Material.AIR, base.getType());
        assertEquals(Material.AIR, base.getRelative(BlockFace.UP).getType());
        assertEquals(0, tinkerer.padCount());
    }

    @Test
    void selectingAnotherClassImmediatelyRestoresOwnedPads() {
        Block base = placePad(0, Material.COAL_BLOCK);

        framework.players().select(owner.getUniqueId(), OfficialClassIds.CIVILIAN);

        assertEquals(Material.AIR, base.getType());
        assertEquals(Material.AIR, base.getRelative(BlockFace.UP).getType());
        assertEquals(0, tinkerer.padCount());
        assertEquals(OfficialClassIds.TINKERER,
                framework.players().active(owner.getUniqueId()).orElseThrow());
    }

    @Test
    void craftingParserRequiresTaggedBookAndKeepsOrdinaryOutput() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        sword.addUnsafeEnchantment(Enchantment.SHARPNESS, 3);
        sword.addUnsafeEnchantment(Enchantment.UNBREAKING, 2);
        ItemStack[] matrix = new ItemStack[9];
        matrix[0] = owner.getInventory().getItem(6).clone();
        matrix[1] = sword;

        TinkererCraftingAbility.ParsedCraft parsed =
                tinkerer.parseCraft(owner, matrix).orElseThrow();

        assertEquals(2, parsed.result().enchantmentCount());
        assertTrue(parsed.result().strippedItem().getEnchantments().isEmpty());
        EnchantmentStorageMeta book = (EnchantmentStorageMeta)
                parsed.result().enchantedBook().getItemMeta();
        assertEquals(3, book.getStoredEnchantLevel(Enchantment.SHARPNESS));
        assertTrue(framework.itemTagger().identify(
                parsed.result().enchantedBook()).isEmpty());

        TinkererCraftingAbility.CompletedCraft completed =
                TinkererCraftingAbility.complete(parsed, matrix);
        assertEquals(9, completed.remainingMatrix()[0].getAmount());
        assertEquals(null, completed.remainingMatrix()[1]);
        assertTrue(completed.strippedItem().getEnchantments().isEmpty());
        assertTrue(framework.itemTagger().identify(completed.enchantedBook()).isEmpty());

        matrix[0] = new ItemStack(Material.BOOK);
        assertTrue(tinkerer.parseCraft(owner, matrix).isEmpty());
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private Block placePad(int x, Material material) {
        Block base = world.getBlockAt(x, 64, 3);
        BlockState replaced = base.getState();
        base.setType(material);
        BlockPlaceEvent event = new BlockPlaceEvent(
                base,
                replaced,
                base.getRelative(BlockFace.DOWN),
                new ItemStack(material),
                owner,
                true,
                EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        assertFalse(event.isCancelled());
        assertEquals(Material.STONE_PRESSURE_PLATE,
                base.getRelative(BlockFace.UP).getType());
        return base;
    }

    private void step(PlayerMock player, Block plate) {
        server.getPluginManager().callEvent(new PlayerInteractEvent(
                player,
                Action.PHYSICAL,
                null,
                plate,
                BlockFace.SELF,
                EquipmentSlot.HAND));
    }

    private static int amount(PlayerMock player, Material material) {
        return java.util.Arrays.stream(player.getInventory().getContents())
                .filter(item -> item != null && item.getType() == material)
                .mapToInt(ItemStack::getAmount)
                .sum();
    }
}
