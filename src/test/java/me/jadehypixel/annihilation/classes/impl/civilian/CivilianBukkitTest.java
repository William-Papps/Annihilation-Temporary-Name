package me.jadehypixel.annihilation.classes.impl.civilian;

import me.jadehypixel.annihilation.classes.ClassFramework;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.game.NexusTarget;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CivilianBukkitTest {
    private ServerMock server;
    private PlayerMock player;
    private WorldMock world;
    private CivilianClass civilian;
    private ClassFramework framework;
    private PlayerMock portableCraftingPlayer;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        player = server.addPlayer("CivilianTester");
        player.teleport(new Location(world, 0.0D, 64.0D, 0.0D));

        civilian = new CivilianClass();
        ClassRegistry registry = new ClassRegistry().register(civilian);
        registry.freeze();
        framework = ClassFramework.create(
                plugin,
                plugin.getConfig(),
                registry,
                playerId -> new me.jadehypixel.annihilation.classes.unlock.PlayerClassAccess(
                        0, Set.of(), Set.of(), false),
                ignored -> List.of(
                        new NexusTarget(TeamId.RED, new Location(world, 10.0D, 64.0D, 0.0D)),
                        new NexusTarget(TeamId.BLUE, new Location(world, 100.0D, 64.0D, 0.0D)),
                        new NexusTarget(TeamId.YELLOW, new Location(world, 0.0D, 64.0D, 150.0D)),
                        new NexusTarget(TeamId.GREEN, new Location(world, -200.0D, 64.0D, 0.0D))),
                openedFor -> portableCraftingPlayer = (PlayerMock) openedFor);
        framework.players().select(player.getUniqueId(), OfficialClassIds.CIVILIAN);
        framework.players().activateSelected(player.getUniqueId());
        framework.loadouts().apply(player, civilian.loadout(), Map.of(), Color.RED);
        framework.nexusCompass().prepare(player);
    }

    @AfterEach
    void tearDown() {
        if (framework != null) {
            framework.shutdown();
        }
        MockBukkit.unmock();
    }

    @Test
    void appliesTheSourcedLoadoutWithTeamArmorAndPersistentClassIdentity() {
        assertSlot(0, Material.WOODEN_SWORD, "sword");
        assertSlot(1, Material.STONE_PICKAXE, "pickaxe");
        assertSlot(2, Material.STONE_AXE, "axe");
        assertSlot(3, Material.STONE_SHOVEL, "shovel");
        assertSlot(4, Material.CHEST, "chest");
        assertSlot(5, Material.BRICK, CivilianClass.CRAFT_O_MATIC.itemId());
        assertSlot(8, Material.COMPASS, "nexus_compass");
        assertEquals(Material.AIR, player.getInventory().getItemInOffHand().getType());

        assertRedArmor(player.getInventory().getHelmet(), Material.LEATHER_HELMET);
        assertRedArmor(player.getInventory().getChestplate(), Material.LEATHER_CHESTPLATE);
        assertRedArmor(player.getInventory().getLeggings(), Material.LEATHER_LEGGINGS);
        assertRedArmor(player.getInventory().getBoots(), Material.LEATHER_BOOTS);
    }

    @Test
    void nexusCompassStartsAtFirstProviderTargetAndCyclesAcrossFourTeams() {
        ItemStack compass = player.getInventory().getItem(8);
        assertCompassTarget(compass, TeamId.RED, 10, 64, 0);

        PlayerInteractEvent event = interact(compass);
        server.getPluginManager().callEvent(event);

        assertEquals(Event.Result.DENY, event.useItemInHand());
        assertCompassTarget(compass, TeamId.BLUE, 100, 64, 0);
        assertEquals(
                Component.text("Compass: Blue Nexus (100m)", NamedTextColor.AQUA),
                player.nextActionBar());

        server.getPluginManager().callEvent(interact(compass));
        assertCompassTarget(compass, TeamId.YELLOW, 0, 64, 150);
        server.getPluginManager().callEvent(interact(compass));
        assertCompassTarget(compass, TeamId.GREEN, -200, 64, 0);
        server.getPluginManager().callEvent(interact(compass));
        assertCompassTarget(compass, TeamId.RED, 10, 64, 0);
    }

    @Test
    void craftOMaticRoutesTheActiveCivilianToPortableCrafting() {
        ItemStack craftOMatic = player.getInventory().getItem(5);
        PlayerInteractEvent event = interact(craftOMatic);

        server.getPluginManager().callEvent(event);

        assertEquals(Event.Result.DENY, event.useItemInHand());
        assertEquals(player, portableCraftingPlayer);
    }

    @Test
    void soulboundStarterItemsCannotBeDroppedButOrdinaryItemsRemain() {
        Item soulboundDrop = world.dropItem(
                player.getLocation(), player.getInventory().getItem(4).clone());
        PlayerDropItemEvent soulbound =
                new PlayerDropItemEvent(player, soulboundDrop);
        server.getPluginManager().callEvent(soulbound);
        assertTrue(soulbound.isCancelled());
        assertFalse(soulboundDrop.isDead());

        Item ordinaryDrop = world.dropItem(
                player.getLocation(), new ItemStack(Material.COBBLESTONE));
        PlayerDropItemEvent ordinary =
                new PlayerDropItemEvent(player, ordinaryDrop);
        server.getPluginManager().callEvent(ordinary);
        assertFalse(ordinary.isCancelled());
        assertFalse(ordinaryDrop.isDead());
    }

    private void assertSlot(int slot, Material material, String itemId) {
        ItemStack item = player.getInventory().getItem(slot);
        assertEquals(material, item.getType());
        assertEquals(
                ClassItemId.of(OfficialClassIds.CIVILIAN, itemId),
                framework.itemTagger().identify(item).orElseThrow());
    }

    private static void assertRedArmor(ItemStack item, Material material) {
        assertEquals(material, item.getType());
        LeatherArmorMeta meta = (LeatherArmorMeta) item.getItemMeta();
        assertEquals(Color.RED, meta.getColor());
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

    private static void assertCompassTarget(
            ItemStack compass,
            TeamId team,
            int x,
            int y,
            int z
    ) {
        CompassMeta meta = (CompassMeta) compass.getItemMeta();
        Location target = meta.getLodestone();
        assertEquals(x, target.getBlockX());
        assertEquals(y, target.getBlockY());
        assertEquals(z, target.getBlockZ());
        assertEquals(
                Component.text(capitalized(team) + " Nexus Compass", NamedTextColor.AQUA)
                        .decoration(TextDecoration.ITALIC, false),
                meta.displayName());
    }

    private static String capitalized(TeamId team) {
        String name = team.name().toLowerCase(java.util.Locale.ROOT);
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
