package me.jadehypixel.annihilation.game.rejoin;

import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class PlayerStateSnapshotTest {
    private ServerMock server;
    private World world;
    private Player player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("arena");
        player = server.addPlayer("Reconnect");
        world.getBlockAt(4, 64, 4).setType(Material.STONE);
        player.teleport(new Location(world, 4.5D, 65.0D, 4.5D));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void restoresExactInventoryVitalsExperienceAndEffectsOnceCaptured() {
        player.getInventory().setItem(
                0, new ItemStack(Material.DIAMOND_SWORD));
        player.getInventory().setHelmet(
                new ItemStack(Material.IRON_HELMET));
        player.getInventory().setItemInOffHand(
                new ItemStack(Material.GOLDEN_APPLE, 3));
        player.getInventory().setHeldItemSlot(2);
        player.setHealth(11.0D);
        player.setFoodLevel(13);
        player.setSaturation(4.5F);
        player.setLevel(17);
        player.setExp(0.4F);
        player.setTotalExperience(322);
        player.setFireTicks(30);
        player.setGameMode(GameMode.SURVIVAL);
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.SPEED, 160, 1));
        PlayerStateSnapshot snapshot =
                PlayerStateSnapshot.capture(player);

        player.getInventory().clear();
        player.getInventory().setHelmet(null);
        player.getInventory().setItemInOffHand(null);
        player.setHealth(20.0D);
        player.setFoodLevel(20);
        player.setSaturation(20.0F);
        player.setLevel(0);
        player.setExp(0.0F);
        player.setTotalExperience(0);
        player.removePotionEffect(PotionEffectType.SPEED);
        ItemStack[] leakedCopy = snapshot.storageContents();
        leakedCopy[0].setAmount(2);

        snapshot.restore(player);

        assertEquals(
                Material.DIAMOND_SWORD,
                player.getInventory().getItem(0).getType());
        assertEquals(1, player.getInventory().getItem(0).getAmount());
        assertEquals(
                Material.IRON_HELMET,
                player.getInventory().getHelmet().getType());
        assertEquals(
                3,
                player.getInventory().getItemInOffHand().getAmount());
        assertEquals(2, player.getInventory().getHeldItemSlot());
        assertEquals(11.0D, player.getHealth());
        assertEquals(13, player.getFoodLevel());
        assertEquals(4.5F, player.getSaturation());
        assertEquals(17, player.getLevel());
        assertEquals(0.4F, player.getExp());
        assertEquals(322, player.getTotalExperience());
        PotionEffect restored =
                player.getPotionEffect(PotionEffectType.SPEED);
        assertNotNull(restored);
        assertEquals(160, restored.getDuration());
        assertEquals(1, restored.getAmplifier());
        assertFalse(snapshot.location().worldId().isBlank());
    }

    @Test
    void equipmentCanBePermanentlyDiscardedForRestrictedRejoin() {
        player.getInventory().setItem(
                0, new ItemStack(Material.DIAMOND_SWORD));
        player.getInventory().setHelmet(
                new ItemStack(Material.IRON_HELMET));
        player.getInventory().setItemInOffHand(
                new ItemStack(Material.SHIELD));
        PlayerStateSnapshot stripped = PlayerStateSnapshot
                .capture(player).withoutEquipment();

        stripped.restore(player);

        assertNull(player.getInventory().getItem(0));
        assertNull(player.getInventory().getHelmet());
        assertEquals(
                Material.AIR,
                player.getInventory().getItemInOffHand().getType());
    }
}
