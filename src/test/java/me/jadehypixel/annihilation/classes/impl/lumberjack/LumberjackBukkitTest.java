package me.jadehypixel.annihilation.classes.impl.lumberjack;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.BlocksAttacks;
import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.combat.BlockingItemService;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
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

class LumberjackBukkitTest {
    private ServerMock server;
    private PlayerMock lumberjackPlayer;
    private PlayerMock enemy;
    private PlayerMock ally;
    private LumberjackClass lumberjack;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        WorldMock world = server.addSimpleWorld("world");
        lumberjackPlayer = addPlayer("LumberjackTester", world, 0.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", world, 2.0D, TeamId.BLUE);
        ally = addPlayer("AllyTester", world, 4.0D, TeamId.RED);

        plugin.getConfig().set("classes.lumberjack.extra-log-chance", 1.0D);
        plugin.getConfig().set("classes.lumberjack.brute-force.duration-seconds", 1);
        plugin.getConfig().set("classes.lumberjack.brute-force.cooldown-seconds", 45);

        lumberjack = new LumberjackClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(lumberjack);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0,
                        Set.of(OfficialClassIds.LUMBERJACK),
                        Set.of(),
                        false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)));
        framework.players().select(lumberjackPlayer.getUniqueId(), OfficialClassIds.LUMBERJACK);
        framework.players().activateSelected(lumberjackPlayer.getUniqueId());
        framework.loadouts().apply(lumberjackPlayer, lumberjack.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTaggedEfficiencyAxeBrickAndNativeBlockingComponents() {
        ItemStack sword = lumberjackPlayer.getInventory().getItem(0);
        ItemStack axe = lumberjackPlayer.getInventory().getItem(2);
        ItemStack bruteForce = lumberjackPlayer.getInventory().getItem(4);

        assertEquals(Material.STONE_AXE, axe.getType());
        assertEquals(1, axe.getEnchantmentLevel(Enchantment.EFFICIENCY));
        assertEquals(LumberjackClass.AXE, framework.itemTagger().identify(axe).orElseThrow());
        assertEquals(Material.BRICKS, bruteForce.getType());
        assertEquals(
                LumberjackClass.BRUTE_FORCE,
                framework.itemTagger().identify(bruteForce).orElseThrow());

        assertTrue(sword.hasData(DataComponentTypes.BLOCKS_ATTACKS));
        assertTrue(axe.hasData(DataComponentTypes.BLOCKS_ATTACKS));
        BlocksAttacks blocking = axe.getData(DataComponentTypes.BLOCKS_ATTACKS);
        assertEquals(0.0F, blocking.blockDelaySeconds());
        assertEquals(
                BlockingItemService.DAMAGE_REDUCTION,
                blocking.damageReductions().getFirst().factor());
        assertEquals(
                BlockingItemService.HORIZONTAL_ANGLE,
                blocking.damageReductions().getFirst().horizontalBlockingAngle());
    }

    @Test
    void awardsMatchingExtraLogsOnlyWhileLumberjackIsActive() {
        framework.logRewards().award(lumberjackPlayer, Material.STRIPPED_CHERRY_WOOD, 1);
        assertEquals(2, count(Material.STRIPPED_CHERRY_WOOD));

        framework.players().activate(lumberjackPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        framework.logRewards().award(lumberjackPlayer, Material.PALE_OAK_LOG, 1);
        assertEquals(1, count(Material.PALE_OAK_LOG));
    }

    @Test
    void passiveAddsOneDamageOnlyForDirectAxeHits() {
        lumberjackPlayer.getInventory().setHeldItemSlot(2);
        EntityDamageByEntityEvent axeHit = damage(lumberjackPlayer, enemy, 5.0D);
        server.getPluginManager().callEvent(axeHit);
        assertEquals(6.0D, axeHit.getDamage());

        lumberjackPlayer.getInventory().setItemInMainHand(new ItemStack(Material.WOODEN_SWORD));
        EntityDamageByEntityEvent swordHit = damage(lumberjackPlayer, enemy, 5.0D);
        server.getPluginManager().callEvent(swordHit);
        assertEquals(5.0D, swordHit.getDamage());
    }

    @Test
    void bruteForceDamagesEveryEnemyArmorPieceByTheHeldAxeTier() {
        enemy.getInventory().setArmorContents(new ItemStack[] {
                new ItemStack(Material.LEATHER_BOOTS),
                new ItemStack(Material.IRON_LEGGINGS),
                new ItemStack(Material.DIAMOND_CHESTPLATE),
                new ItemStack(Material.NETHERITE_HELMET)
        });
        ally.getInventory().setHelmet(new ItemStack(Material.IRON_HELMET));
        lumberjackPlayer.getInventory().setHeldItemSlot(2);
        activateBruteForce();

        server.getPluginManager().callEvent(damage(lumberjackPlayer, enemy, 5.0D));
        for (ItemStack piece : enemy.getInventory().getArmorContents()) {
            assertEquals(6, ((Damageable) piece.getItemMeta()).getDamage());
        }

        server.getPluginManager().callEvent(damage(lumberjackPlayer, ally, 5.0D));
        assertEquals(0, ((Damageable) ally.getInventory().getHelmet().getItemMeta()).getDamage());
    }

    @Test
    void classChangeEndsBruteForceButPreservesCooldownUntilRoundEnd() {
        enemy.getInventory().setHelmet(new ItemStack(Material.IRON_HELMET));
        lumberjackPlayer.getInventory().setHeldItemSlot(2);
        activateBruteForce();
        framework.players().activate(lumberjackPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);

        server.getPluginManager().callEvent(damage(lumberjackPlayer, enemy, 5.0D));
        assertEquals(0, ((Damageable) enemy.getInventory().getHelmet().getItemMeta()).getDamage());
        assertEquals(1, framework.cooldowns().activeCount());

        framework.endRound();
        assertEquals(0, framework.cooldowns().activeCount());
    }

    @Test
    void ordinaryAcquiredSwordsGainBlockingButOrdinaryAxesDoNot() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        server.getPluginManager().callEvent(interact(sword));
        assertTrue(sword.hasData(DataComponentTypes.BLOCKS_ATTACKS));

        ItemStack axe = new ItemStack(Material.DIAMOND_AXE);
        server.getPluginManager().callEvent(interact(axe));
        assertFalse(axe.hasData(DataComponentTypes.BLOCKS_ATTACKS));
    }

    private PlayerMock addPlayer(String name, WorldMock world, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private void activateBruteForce() {
        PlayerInteractEvent event = interact(lumberjackPlayer.getInventory().getItem(4));
        server.getPluginManager().callEvent(event);
        assertEquals(Event.Result.DENY, event.useItemInHand());
    }

    private PlayerInteractEvent interact(ItemStack item) {
        return new PlayerInteractEvent(
                lumberjackPlayer,
                Action.RIGHT_CLICK_AIR,
                item,
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
    }

    @SuppressWarnings("removal")
    private EntityDamageByEntityEvent damage(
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

    private int count(Material material) {
        return lumberjackPlayer.getInventory().all(material).values().stream()
                .mapToInt(ItemStack::getAmount)
                .sum();
    }
}
