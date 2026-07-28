package me.jadehypixel.annihilation.shop;

import me.jadehypixel.annihilation.game.GamePhase;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopCatalogTest {
    private final ShopCatalog catalog = ShopCatalog.official();

    @Test
    void definesEveryRequestedSlotQuantityAndPrice() {
        List<Expected> expected = List.of(
                item(ShopType.WEAPONS, 10, Material.IRON_HELMET, 1, Material.GOLD_INGOT, 3),
                item(ShopType.WEAPONS, 19, Material.IRON_CHESTPLATE, 1, Material.GOLD_INGOT, 5),
                item(ShopType.WEAPONS, 28, Material.IRON_LEGGINGS, 1, Material.GOLD_INGOT, 5),
                item(ShopType.WEAPONS, 37, Material.IRON_BOOTS, 1, Material.GOLD_INGOT, 3),
                item(ShopType.WEAPONS, 12, Material.IRON_SWORD, 1, Material.GOLD_INGOT, 1),
                new Expected(ShopType.WEAPONS, 21, Material.NETHERITE_SWORD, 1,
                        Material.DIAMOND, 10, GamePhase.PHASE_5),
                item(ShopType.WEAPONS, 30, Material.BOW, 1, Material.GOLD_INGOT, 1),
                item(ShopType.WEAPONS, 39, Material.ARROW, 16, Material.GOLD_INGOT, 1),
                item(ShopType.WEAPONS, 14, Material.COOKED_BEEF, 10, Material.GOLD_INGOT, 5),
                item(ShopType.WEAPONS, 15, Material.CAKE, 1, Material.GOLD_INGOT, 1),
                item(ShopType.WEAPONS, 16, Material.COBWEB, 1, Material.GOLD_INGOT, 1),
                item(ShopType.WEAPONS, 23, Material.EXPERIENCE_BOTTLE, 3, Material.GOLD_INGOT, 2),
                item(ShopType.WEAPONS, 24, Material.ENDER_PEARL, 1, Material.GOLD_INGOT, 35),
                item(ShopType.WEAPONS, 25, Material.MILK_BUCKET, 1, Material.GOLD_INGOT, 5),
                item(ShopType.WEAPONS, 41, Material.IRON_DOOR, 1, Material.GOLD_INGOT, 10),
                item(ShopType.WEAPONS, 42, Material.SPONGE, 1, Material.GOLD_INGOT, 5),
                item(ShopType.WEAPONS, 43, Material.SEA_LANTERN, 1, Material.GOLD_INGOT, 20),
                item(ShopType.BREWING, 10, Material.BREWING_STAND, 1, Material.GOLD_INGOT, 10),
                item(ShopType.BREWING, 19, Material.GLASS_BOTTLE, 3, Material.GOLD_INGOT, 1),
                item(ShopType.BREWING, 12, Material.NETHER_WART, 1, Material.GOLD_INGOT, 5),
                item(ShopType.BREWING, 13, Material.REDSTONE, 1, Material.GOLD_INGOT, 3),
                item(ShopType.BREWING, 14, Material.FERMENTED_SPIDER_EYE, 1,
                        Material.GOLD_INGOT, 3),
                item(ShopType.BREWING, 15, Material.MAGMA_CREAM, 1, Material.GOLD_INGOT, 2),
                item(ShopType.BREWING, 16, Material.SUGAR, 1, Material.GOLD_INGOT, 2),
                item(ShopType.BREWING, 21, Material.GLISTERING_MELON_SLICE, 1,
                        Material.GOLD_INGOT, 2),
                item(ShopType.BREWING, 22, Material.GHAST_TEAR, 1, Material.GOLD_INGOT, 15),
                item(ShopType.BREWING, 23, Material.GOLDEN_CARROT, 1, Material.GOLD_INGOT, 2),
                item(ShopType.BREWING, 24, Material.SPIDER_EYE, 1, Material.GOLD_INGOT, 2),
                new Expected(ShopType.BREWING, 25, Material.BLAZE_POWDER, 1,
                        Material.GOLD_INGOT, 15, GamePhase.PHASE_4));

        assertEquals(17, catalog.entries(ShopType.WEAPONS).size());
        assertEquals(12, catalog.entries(ShopType.BREWING).size());
        for (Expected value : expected) {
            ShopEntry actual = catalog.entryAt(value.type(), value.slot()).orElseThrow();
            assertEquals(value.material(), actual.rewardMaterial(), actual.id());
            assertEquals(value.amount(), actual.rewardAmount(), actual.id());
            assertEquals(value.currency(), actual.currencyMaterial(), actual.id());
            assertEquals(value.cost(), actual.currencyAmount(), actual.id());
            assertEquals(value.minimumPhase(), actual.minimumPhase(), actual.id());
        }
    }

    @Test
    void definesTheExactPhaseGatedEntriesAndCurrencies() {
        ShopEntry sword = catalog.entryAt(ShopType.WEAPONS, 21).orElseThrow();
        assertEquals(Material.NETHERITE_SWORD, sword.rewardMaterial());
        assertEquals(Material.DIAMOND, sword.currencyMaterial());
        assertEquals(10, sword.currencyAmount());
        assertFalse(sword.isAvailable(GamePhase.PHASE_4));
        assertTrue(sword.isAvailable(GamePhase.PHASE_5));

        ShopEntry powder = catalog.entryAt(ShopType.BREWING, 25).orElseThrow();
        assertEquals(Material.BLAZE_POWDER, powder.rewardMaterial());
        assertFalse(powder.isAvailable(GamePhase.PHASE_3));
        assertTrue(powder.isAvailable(GamePhase.PHASE_4));
        assertTrue(powder.isAvailable(GamePhase.PHASE_5));
    }

    @Test
    void definesRequiredStackedRewardsAndFutureProviderBoundaries() {
        assertEquals(16, catalog.entryAt(ShopType.WEAPONS, 39).orElseThrow().rewardAmount());
        assertEquals(10, catalog.entryAt(ShopType.WEAPONS, 14).orElseThrow().rewardAmount());
        assertEquals(3, catalog.entryAt(ShopType.WEAPONS, 23).orElseThrow().rewardAmount());
        assertEquals(3, catalog.entryAt(ShopType.BREWING, 19).orElseThrow().rewardAmount());
        assertEquals("team-door",
                catalog.entryAt(ShopType.WEAPONS, 41).orElseThrow().rewardProvider());
        assertEquals("delaying-block",
                catalog.entryAt(ShopType.WEAPONS, 43).orElseThrow().rewardProvider());
    }

    private static Expected item(
            ShopType type,
            int slot,
            Material material,
            int amount,
            Material currency,
            int cost
    ) {
        return new Expected(type, slot, material, amount, currency, cost, null);
    }

    private record Expected(
            ShopType type,
            int slot,
            Material material,
            int amount,
            Material currency,
            int cost,
            GamePhase minimumPhase
    ) {
    }
}
