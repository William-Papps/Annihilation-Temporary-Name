package me.jadehypixel.annihilation.shop;

import me.jadehypixel.annihilation.game.GamePhase;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PhysicalShopServiceTest {
    private ServerMock server;
    private PhysicalShopService shops;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        shops = new PhysicalShopService(
                ShopCatalog.official(),
                new ShopRewardFactory(),
                ignored -> Optional.of(GamePhase.PHASE_1),
                ignored -> true);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void weaponLayoutUsesExactSizeSlotsAndFillers() {
        Inventory inventory = shops.createInventory(ShopType.WEAPONS, GamePhase.PHASE_1);

        assertEquals(54, inventory.getSize());
        assertInstanceOf(ShopInventoryHolder.class, inventory.getHolder());
        assertEquals(Material.IRON_HELMET, inventory.getItem(10).getType());
        assertEquals(Material.IRON_CHESTPLATE, inventory.getItem(19).getType());
        assertEquals(Material.ARROW, inventory.getItem(39).getType());
        assertEquals(16, inventory.getItem(39).getAmount());
        assertEquals(Material.GRAY_STAINED_GLASS_PANE, inventory.getItem(21).getType());
        assertEquals(Material.GRAY_STAINED_GLASS_PANE, inventory.getItem(0).getType());
    }

    @Test
    void weaponPhaseFiveEntryAppearsAtItsRegisteredSlot() {
        Inventory inventory = shops.createInventory(ShopType.WEAPONS, GamePhase.PHASE_5);

        assertEquals(Material.NETHERITE_SWORD, inventory.getItem(21).getType());
    }

    @Test
    void brewingLayoutHidesPowderUntilPhaseFour() {
        Inventory phaseThree = shops.createInventory(ShopType.BREWING, GamePhase.PHASE_3);
        Inventory phaseFour = shops.createInventory(ShopType.BREWING, GamePhase.PHASE_4);

        assertEquals(36, phaseThree.getSize());
        assertEquals(Material.GRAY_STAINED_GLASS_PANE, phaseThree.getItem(25).getType());
        assertEquals(Material.BLAZE_POWDER, phaseFour.getItem(25).getType());
        assertEquals(Material.GLASS_BOTTLE, phaseFour.getItem(19).getType());
        assertEquals(3, phaseFour.getItem(19).getAmount());
    }

    @Test
    void resolvesThePhaseForThePlayerOpeningTheShop() {
        PlayerMock phaseOnePlayer = server.addPlayer("phase-one");
        PlayerMock phaseFivePlayer = server.addPlayer("phase-five");
        PhysicalShopService playerScopedShops = new PhysicalShopService(
                ShopCatalog.official(),
                new ShopRewardFactory(),
                player -> Optional.of(player.getUniqueId().equals(
                        phaseFivePlayer.getUniqueId())
                        ? GamePhase.PHASE_5 : GamePhase.PHASE_1),
                ignored -> true);

        assertTrue(playerScopedShops.open(phaseOnePlayer, ShopType.WEAPONS));
        assertEquals(Material.GRAY_STAINED_GLASS_PANE, phaseOnePlayer
                .getOpenInventory().getTopInventory().getItem(21).getType());
        phaseOnePlayer.closeInventory();

        assertTrue(playerScopedShops.open(phaseFivePlayer, ShopType.WEAPONS));
        assertEquals(Material.NETHERITE_SWORD, phaseFivePlayer
                .getOpenInventory().getTopInventory().getItem(21).getType());
    }
}
