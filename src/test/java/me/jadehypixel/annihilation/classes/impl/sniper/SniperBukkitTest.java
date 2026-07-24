package me.jadehypixel.annihilation.classes.impl.sniper;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.impl.civilian.CivilianClass;
import me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess;
import me.jadehypixel.annihilation.game.NexusTargetProvider;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Arrow;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SniperBukkitTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;
    private PluginMock plugin;
    private SniperClass sniper;
    private ClassFramework framework;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        player = server.addPlayer("SniperTester");
        player.teleport(new Location(world, 0.0D, 65.0D, 0.0D));
        sniper = new SniperClass();
        ClassRegistry registry = new ClassRegistry()
                .register(new CivilianClass())
                .register(sniper);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                ignored -> new PlayerClassAccess(
                        50_000, Set.of(OfficialClassIds.SNIPER), Set.of(), false),
                NexusTargetProvider.empty());
        framework.players().select(player.getUniqueId(), OfficialClassIds.SNIPER);
        framework.players().activateSelected(player.getUniqueId());
        framework.loadouts().apply(player, sniper.loadout(), Map.of(), Color.RED);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void starterLoadoutIsACompoundBowInNormalModeWithThirtyTwoArrows() {
        ItemStack bow = player.getInventory().getItem(4);
        ItemStack arrows = player.getInventory().getItem(5);

        assertEquals(Material.BOW, bow.getType());
        assertEquals(SniperClass.COMPOUND_BOW,
                framework.itemTagger().identify(bow).orElseThrow());
        assertEquals(SniperBowMode.NORMAL, sniper.mode(bow));
        assertEquals(Material.ARROW, arrows.getType());
        assertEquals(32, arrows.getAmount());
    }

    @Test
    void firstClickConvertsAnOrdinaryBowAndFurtherClicksToggleItsMode() {
        ItemStack ordinary = new ItemStack(Material.BOW);
        player.getInventory().setItem(6, ordinary);

        leftClick(6);
        assertEquals(SniperBowMode.SNIPER,
                sniper.mode(player.getInventory().getItem(6)));

        leftClick(6);
        assertEquals(SniperBowMode.NORMAL,
                sniper.mode(player.getInventory().getItem(6)));

        leftClick(6);
        assertEquals(SniperBowMode.SNIPER,
                sniper.mode(player.getInventory().getItem(6)));
    }

    @Test
    void bossBuffBowsAreExcludedFromConversion() {
        ItemStack bossBow = new ItemStack(Material.BOW);
        ItemMeta meta = bossBow.getItemMeta();
        meta.getPersistentDataContainer().set(
                new NamespacedKey(plugin, "boss_loot_item"),
                PersistentDataType.STRING,
                "test_boss_bow");
        bossBow.setItemMeta(meta);
        player.getInventory().setItem(6, bossBow);

        leftClick(6);

        assertNull(sniper.mode(player.getInventory().getItem(6)));
    }

    @Test
    void normalModeLeavesVanillaShotsUntouched() {
        ItemStack bow = player.getInventory().getItem(4);
        Arrow arrow = arrowWithVanillaMotion();

        EntityShootBowEvent shot = shoot(bow, arrow, 1.0F, true);

        assertFalse(shot.isCancelled());
        assertEquals(new Vector(0.0D, 0.0D, 3.0D), arrow.getVelocity());
        assertTrue(arrow.hasGravity());
        assertEquals(2.0D, arrow.getDamage());
        assertEquals(0, damage(bow));
        assertEquals(0, sniper.trackedProjectileCount());
    }

    @Test
    void sniperModeRejectsPartialDrawWithoutChargingDurability() {
        ItemStack bow = player.getInventory().getItem(4);
        leftClick(4);
        Arrow arrow = arrowWithVanillaMotion();

        EntityShootBowEvent shot = shoot(bow, arrow, 0.999F, true);

        assertTrue(shot.isCancelled());
        assertTrue(arrow.hasGravity());
        assertEquals(0, damage(bow));
        assertEquals(0, sniper.trackedProjectileCount());
    }

    @Test
    @SuppressWarnings("removal") // Bukkit exposes no non-deprecated factory for this event.
    void fullSniperShotIsStraightFastDamageNeutralAndUsesExactDurability() {
        ItemStack bow = player.getInventory().getItem(4);
        leftClick(4);
        player.setRotation(15.0F, 10.0F);
        Arrow arrow = arrowWithVanillaMotion();

        EntityShootBowEvent shot = shoot(bow, arrow, 1.0F, true);

        assertFalse(shot.isCancelled());
        assertTrue(shot.shouldConsumeItem());
        assertEquals(new Vector(0.0D, 0.0D, 7.5D), arrow.getVelocity());
        assertFalse(arrow.hasGravity());
        assertEquals(0.8D, arrow.getDamage(), 0.000_001D);
        assertEquals(5, damage(bow));
        assertEquals(1, sniper.trackedProjectileCount());

        PlayerItemDamageEvent nativeDamage = new PlayerItemDamageEvent(player, bow, 1);
        server.getPluginManager().callEvent(nativeDamage);
        assertTrue(nativeDamage.isCancelled());

        server.getScheduler().performTicks(1L);
        assertEquals(8.0F, player.getPitch(), 0.000_001F);
    }

    @Test
    void infinityAndUnbreakingUseThePublishedSevenDurabilityMinimum() {
        ItemStack bow = player.getInventory().getItem(4);
        bow.addUnsafeEnchantment(Enchantment.INFINITY, 1);
        bow.addUnsafeEnchantment(Enchantment.UNBREAKING, 8);
        leftClick(4);
        Arrow arrow = arrowWithVanillaMotion();

        EntityShootBowEvent shot = shoot(bow, arrow, 1.0F, false);

        assertFalse(shot.shouldConsumeItem());
        assertEquals(7, damage(bow));
    }

    @Test
    void projectileStopsAtThePublishedTrueRangeAndRoundCleanupIsSafe() {
        ItemStack bow = player.getInventory().getItem(4);
        leftClick(4);
        Arrow arrow = arrowWithVanillaMotion();
        shoot(bow, arrow, 1.0F, true);
        arrow.teleport(arrow.getLocation().add(0.0D, 0.0D, 113.0D));

        server.getScheduler().performTicks(1L);

        assertEquals(0, sniper.trackedProjectileCount());
        assertFalse(arrow.isValid());
        framework.endRound();
        assertEquals(0, sniper.trackedProjectileCount());
    }

    @Test
    void classExitPreventsFurtherConversion() {
        ItemStack ordinary = new ItemStack(Material.BOW);
        player.getInventory().setItem(6, ordinary);
        framework.players().activate(player.getUniqueId(), OfficialClassIds.CIVILIAN);

        leftClick(6);

        assertNull(sniper.mode(ordinary));
    }

    private void leftClick(int slot) {
        player.getInventory().setHeldItemSlot(slot);
        ItemStack item = player.getInventory().getItemInMainHand();
        server.getPluginManager().callEvent(new PlayerInteractEvent(
                player,
                Action.LEFT_CLICK_AIR,
                item,
                null,
                BlockFace.SELF,
                EquipmentSlot.HAND));
    }

    private Arrow arrowWithVanillaMotion() {
        Arrow arrow = world.spawn(player.getEyeLocation(), Arrow.class);
        arrow.setShooter(player);
        arrow.setVelocity(new Vector(0.0D, 0.0D, 3.0D));
        arrow.setDamage(2.0D);
        return arrow;
    }

    private EntityShootBowEvent shoot(
            ItemStack bow,
            Arrow arrow,
            float force,
            boolean consumeArrow
    ) {
        EntityShootBowEvent event = new EntityShootBowEvent(
                player,
                bow,
                player.getInventory().getItem(5),
                arrow,
                EquipmentSlot.HAND,
                force,
                consumeArrow);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private static int damage(ItemStack item) {
        return ((Damageable) item.getItemMeta()).getDamage();
    }
}
