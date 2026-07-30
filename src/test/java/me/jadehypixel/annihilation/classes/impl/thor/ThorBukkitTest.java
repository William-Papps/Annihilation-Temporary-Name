package me.jadehypixel.annihilation.classes.impl.thor;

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
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThorBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock thorPlayer;
    private PlayerMock enemy;
    private PlayerMock invisibleEnemy;
    private PlayerMock ally;
    private PlayerMock outsideEnemy;
    private ThorClass thor;
    private ClassFramework framework;
    private RecordingCombatService combat;
    private final Map<UUID, TeamId> teams = new HashMap<>();
    private final List<Location> lightningLocations = new ArrayList<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        thorPlayer = addPlayer("ThorTester", 0.0D, TeamId.RED);
        enemy = addPlayer("EnemyTester", 2.0D, TeamId.BLUE);
        invisibleEnemy = addPlayer("InvisibleEnemy", 9.0D, TeamId.BLUE);
        ally = addPlayer("AllyTester", 4.0D, TeamId.RED);
        outsideEnemy = addPlayer("OutsideEnemy", 11.0D, TeamId.BLUE);
        invisibleEnemy.setInvisible(true);

        thor = new ThorClass(location -> lightningLocations.add(location.clone()));
        combat = new RecordingCombatService();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(thor);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        0,
                        Set.of(OfficialClassIds.THOR),
                        Set.of(),
                        false),
                NexusTargetProvider.empty(),
                ignored -> {
                },
                playerId -> Optional.ofNullable(teams.get(playerId)),
                combat);
        framework.players().select(thorPlayer.getUniqueId(), OfficialClassIds.THOR);
        framework.players().activateSelected(thorPlayer.getUniqueId());
        framework.loadouts().apply(thorPlayer, thor.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTheExactHammerInPlaceOfTheWoodenShovel() {
        ItemStack sword = thorPlayer.getInventory().getItem(0);
        ItemStack hammer = thorPlayer.getInventory().getItem(3);

        assertEquals(Material.WOODEN_SWORD, sword.getType());
        assertTrue(sword.hasData(DataComponentTypes.BLOCKS_ATTACKS));
        assertEquals(Material.WOODEN_PICKAXE, thorPlayer.getInventory().getItem(1).getType());
        assertEquals(Material.WOODEN_AXE, thorPlayer.getInventory().getItem(2).getType());
        assertEquals(Material.GOLDEN_AXE, hammer.getType());
        assertEquals(10, hammer.getEnchantmentLevel(Enchantment.UNBREAKING));
        assertEquals(1, hammer.getEnchantmentLevel(Enchantment.KNOCKBACK));
        assertEquals(ThorClass.HAMMER,
                framework.itemTagger().identify(hammer).orElseThrow());
        assertFalse(thorPlayer.getInventory().contains(Material.WOODEN_SHOVEL));
    }

    @Test
    void strikesOnlyTheStrongestGearedNearbyEnemyWithMagicDamage() {
        invisibleEnemy.getInventory().setChestplate(
                new ItemStack(Material.DIAMOND_CHESTPLATE));
        PlayerInteractEvent interaction = activateHammer();

        assertEquals(Event.Result.DENY, interaction.useItemInHand());
        assertEquals(Event.Result.DENY, interaction.useInteractedBlock());
        assertEquals(1, combat.hits().size());
        assertEquals(invisibleEnemy.getUniqueId(),
                combat.hits().getFirst().targetId());
        assertTrue(combat.hits().stream().allMatch(hit -> hit.attackerId().equals(
                thorPlayer.getUniqueId())));
        assertTrue(combat.hits().stream().allMatch(hit -> hit.damage().equals(
                new ClassDamage(5.0D, DamageKind.MAGIC, false, false, true))));
        assertEquals(1, lightningLocations.size());
        assertEquals(1, framework.cooldowns().activeCount());
        var resistance = thorPlayer.getPotionEffect(PotionEffectType.RESISTANCE);
        assertNotNull(resistance);
        assertEquals(0, resistance.getAmplifier());
        assertTrue(resistance.getDuration() >= 400);
    }

    @Test
    void blockedCooldownDoesNotStrikeOrReapplyResistance() {
        activateHammer();
        combat.clear();
        thorPlayer.removePotionEffect(PotionEffectType.RESISTANCE);

        activateHammer();

        assertTrue(combat.hits().isEmpty());
        assertFalse(thorPlayer.hasPotionEffect(PotionEffectType.RESISTANCE));
        assertEquals(1, framework.cooldowns().activeCount());
    }

    @Test
    void emptyActivationStillStartsCooldownAndGrantsResistance() {
        enemy.teleport(new Location(world, 20.0D, 64.0D, 0.0D));
        invisibleEnemy.teleport(new Location(world, 20.0D, 64.0D, 2.0D));

        activateHammer();

        assertTrue(combat.hits().isEmpty());
        assertTrue(thorPlayer.hasPotionEffect(PotionEffectType.RESISTANCE));
        assertEquals(1, framework.cooldowns().activeCount());
    }

    @Test
    void classChangePreservesOrdinaryResistanceAndCooldownUntilRoundEnd() {
        activateHammer();
        framework.players().activate(thorPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);

        assertTrue(thorPlayer.hasPotionEffect(PotionEffectType.RESISTANCE));
        assertEquals(1, framework.cooldowns().activeCount());

        framework.endRound();
        assertEquals(0, framework.cooldowns().activeCount());
    }

    @Test
    void ignoresUntaggedAxesAndTheTaggedHammerWhenThorIsInactive() {
        PlayerInteractEvent ordinary = interact(new ItemStack(Material.GOLDEN_AXE));
        server.getPluginManager().callEvent(ordinary);
        assertTrue(combat.hits().isEmpty());
        assertEquals(Event.Result.DEFAULT, ordinary.useItemInHand());

        framework.players().activate(thorPlayer.getUniqueId(), OfficialClassIds.CIVILIAN);
        PlayerInteractEvent inactive = interact(thorPlayer.getInventory().getItem(3));
        server.getPluginManager().callEvent(inactive);
        assertTrue(combat.hits().isEmpty());
        assertEquals(Event.Result.DEFAULT, inactive.useItemInHand());
    }

    private PlayerMock addPlayer(String name, double x, TeamId team) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x, 64.0D, 0.0D));
        teams.put(player.getUniqueId(), team);
        return player;
    }

    private PlayerInteractEvent activateHammer() {
        PlayerInteractEvent event = interact(thorPlayer.getInventory().getItem(3));
        server.getPluginManager().callEvent(event);
        return event;
    }

    private PlayerInteractEvent interact(ItemStack item) {
        return new PlayerInteractEvent(
                thorPlayer,
                Action.RIGHT_CLICK_AIR,
                item,
                null,
                org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND);
    }
}
