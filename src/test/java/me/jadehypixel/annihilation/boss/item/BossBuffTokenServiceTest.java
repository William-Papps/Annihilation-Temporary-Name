package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.boss.BossType;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BossBuffTokenServiceTest {
    private BossBuffTokenService tokens;
    private Player player;
    private UUID encounter;

    @BeforeEach
    void setUp() {
        var server = MockBukkit.mock();
        Plugin plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        tokens = new BossBuffTokenService(plugin);
        player = server.addPlayer();
        encounter = UUID.randomUUID();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void successfulSelectionConsumesOneTokenAndRejectsCopies() {
        ItemStack token = tokens.create(
                "match", encounter, BossType.THE_WITHER, TeamId.RED);
        UUID tokenId = tokens.read(token).orElseThrow().id();
        player.getInventory().addItem(token);
        player.getInventory().addItem(token.clone());

        assertEquals(BossBuffTokenService.RedemptionResult.SUCCESS,
                tokens.redeem(player.getInventory(), tokenId,
                        new ItemStack(Material.DIAMOND_SWORD)));
        assertTrue(tokens.redeemed(tokenId));
        assertEquals(BossBuffTokenService.RedemptionResult.REDEEMED,
                tokens.redeem(player.getInventory(), tokenId,
                        new ItemStack(Material.DIAMOND_AXE)));
    }

    @Test
    void fullStorageDoesNotConsumeOffhandToken() {
        for (int slot = 0; slot < player.getInventory().getStorageContents().length; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.COBBLESTONE, 64));
        }
        ItemStack token = tokens.create(
                "match", encounter, BossType.CELARIEL, TeamId.BLUE);
        UUID tokenId = tokens.read(token).orElseThrow().id();
        player.getInventory().setItemInOffHand(token);

        assertEquals(BossBuffTokenService.RedemptionResult.INVENTORY_FULL,
                tokens.redeem(player.getInventory(), tokenId,
                        new ItemStack(Material.DIAMOND_SWORD)));
        assertTrue(tokens.read(player.getInventory().getItemInOffHand()).isPresent());
        assertFalse(tokens.redeemed(tokenId));
    }
}
