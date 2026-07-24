package me.jadehypixel.annihilation.classes.impl.enchanter;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import me.jadehypixel.annihilation.progression.AnnihilationXpService;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageEvent;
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

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnchanterBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock owner;
    private PlayerMock ally;
    private PlayerMock enemy;
    private EnchanterClass enchanter;
    private ClassFramework framework;
    private final Map<UUID, TeamId> teams = new HashMap<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        plugin.getConfig().set("classes.enchanter.enchant.upgrade-chance", 1.0D);
        world = server.addSimpleWorld("world");
        owner = addPlayer("EnchanterOwner", 0.0D, 64.0D, 0.0D, TeamId.RED);
        ally = addPlayer("EnchanterAlly", 6.0D, 64.0D, 8.0D, TeamId.RED);
        enemy = addPlayer("EnchanterEnemy", 1.0D, 64.0D, 0.0D, TeamId.BLUE);
        enchanter = new EnchanterClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(enchanter);
        registry.freeze();
        framework = ClassFramework.createWithGameServices(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.ENCHANTER), Set.of(), false),
                NexusTargetProvider.empty(),
                playerId -> java.util.Optional.ofNullable(teams.get(playerId)),
                AnnihilationXpService.none(),
                me.jadehypixel.annihilation.nexus.NexusHealthService.empty());
        activate(owner, OfficialClassIds.ENCHANTER);
        activate(ally, OfficialClassIds.CIVILIAN);
        activate(enemy, OfficialClassIds.CIVILIAN);
        framework.loadouts().apply(owner, enchanter.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesGoldenSwordWoodenToolsAndTaggedIntensifier() {
        assertEquals(Material.GOLDEN_SWORD, owner.getInventory().getItem(0).getType());
        assertEquals(Material.WOODEN_PICKAXE, owner.getInventory().getItem(1).getType());
        assertEquals(Material.WOODEN_AXE, owner.getInventory().getItem(2).getType());
        assertEquals(EnchanterClass.INTENSIFIER,
                framework.itemTagger().identify(owner.getInventory().getItem(3)).orElseThrow());
    }

    @Test
    void selfAndAlliedAuraMultipliersComposeWithoutBoostingTheCasterTwice() {
        assertEquals(2.0D, enchanter.resourceExperienceMultiplier(owner));
        assertEquals(1.0D, enchanter.resourceExperienceMultiplier(ally));
        assertTrue(enchanter.activateIntensifier(owner));

        assertEquals(2.0D, enchanter.resourceExperienceMultiplier(owner));
        assertEquals(1.25D, enchanter.resourceExperienceMultiplier(ally));
        assertEquals(1.0D, enchanter.resourceExperienceMultiplier(enemy));

        activate(ally, OfficialClassIds.ENCHANTER);
        assertEquals(2.5D, enchanter.resourceExperienceMultiplier(ally));
        ally.teleport(new Location(world, 10.01D, 64.0D, 0.0D));
        assertEquals(2.0D, enchanter.resourceExperienceMultiplier(ally));
    }

    @Test
    void resourceServicePreservesFractionalIntensifierExperience() {
        assertTrue(enchanter.activateIntensifier(owner));

        for (int index = 0; index < 4; index++) {
            framework.resourceExperience().award(ally, 1);
        }

        assertEquals(5, ally.getTotalExperience());
        assertEquals(0.0D,
                framework.resourceExperience().fractionalExperience(ally.getUniqueId()));
    }

    @Test
    void taggedRightClickStartsOneThirtySecondAuraAndFullCooldown() {
        ItemStack intensifier = owner.getInventory().getItem(3);
        PlayerInteractEvent event = new PlayerInteractEvent(
                owner, Action.RIGHT_CLICK_AIR, intensifier, null, null, EquipmentSlot.HAND);

        server.getPluginManager().callEvent(event);

        assertEquals(Event.Result.DENY, event.useItemInHand());
        assertEquals(1, enchanter.activeAuraCount());
        teams.remove(ally.getUniqueId());
        server.getScheduler().performTicks(600L);
        assertEquals(0, enchanter.activeAuraCount());
        assertFalse(enchanter.activateIntensifier(owner));
    }

    @Test
    void unequipEndsAuraButDoesNotEraseCooldown() {
        assertTrue(enchanter.activateIntensifier(owner));

        framework.players().deactivate(owner.getUniqueId(), UnequipReason.DEATH);

        assertEquals(0, enchanter.activeAuraCount());
        activate(owner, OfficialClassIds.ENCHANTER);
        assertFalse(enchanter.activateIntensifier(owner));
    }

    @Test
    void xpShieldUsesFinalDamageAtTheSevenHpBoundary() {
        owner.setHealth(10.0D);
        owner.setLevel(5);
        EntityDamageEvent damage = damage(DamageType.PLAYER_ATTACK, 5.0D);

        server.getPluginManager().callEvent(damage);

        assertEquals(3.0D, damage.getFinalDamage(), 0.000_001D);
        assertEquals(3, owner.getLevel());

        owner.setHealth(7.0D);
        EntityDamageEvent second = damage(DamageType.PLAYER_ATTACK, 5.0D);
        server.getPluginManager().callEvent(second);
        assertEquals(2.0D, second.getFinalDamage(), 0.000_001D);
        assertEquals(0, owner.getLevel());
    }

    @Test
    void trueDamageAndCancelledDamageBypassXpShield() {
        owner.setHealth(7.0D);
        owner.setLevel(10);
        EntityDamageEvent trueDamage = damage(DamageType.GENERIC_KILL, 20.0D);
        server.getPluginManager().callEvent(trueDamage);
        assertEquals(20.0D, trueDamage.getFinalDamage(), 0.000_001D);
        assertEquals(10, owner.getLevel());

        EntityDamageEvent cancelled = damage(DamageType.PLAYER_ATTACK, 5.0D);
        cancelled.setCancelled(true);
        server.getPluginManager().callEvent(cancelled);
        assertEquals(5.0D, cancelled.getFinalDamage(), 0.000_001D);
        assertEquals(10, owner.getLevel());
    }

    @Test
    void successfulEnchantRollRaisesExactlyOneEligibleEnchantWithinItsCap() {
        Map<Enchantment, Integer> additions = new LinkedHashMap<>();
        additions.put(Enchantment.SHARPNESS, 4);
        additions.put(Enchantment.EFFICIENCY, 4);
        additions.put(Enchantment.UNBREAKING, 3);
        world.getBlockAt(0, 64, 2).setType(Material.ENCHANTING_TABLE);
        EnchantItemEvent event = new EnchantItemEvent(
                owner,
                owner.getOpenInventory(),
                world.getBlockAt(0, 64, 2),
                new ItemStack(Material.DIAMOND_PICKAXE),
                30,
                additions,
                Enchantment.EFFICIENCY,
                4,
                2);

        server.getPluginManager().callEvent(event);

        Map<Enchantment, Integer> results = event.getEnchantsToAdd();
        long upgraded = results.entrySet().stream()
                .filter(entry -> entry.getValue() == entry.getKey().getMaxLevel())
                .filter(entry -> entry.getKey() != Enchantment.UNBREAKING)
                .count();
        assertEquals(1, upgraded);
        assertEquals(3, results.get(Enchantment.UNBREAKING));
    }

    private EntityDamageEvent damage(DamageType type, double amount) {
        return new EntityDamageEvent(
                owner,
                type == DamageType.GENERIC_KILL
                        ? EntityDamageEvent.DamageCause.KILL
                        : EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                DamageSource.builder(type).build(),
                amount);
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

    private void activate(PlayerMock player, me.jadehypixel.annihilation.classes.ClassId classId) {
        framework.players().select(player.getUniqueId(), classId);
        framework.players().activateSelected(player.getUniqueId());
    }
}
