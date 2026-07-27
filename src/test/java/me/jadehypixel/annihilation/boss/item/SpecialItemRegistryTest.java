package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.boss.BossType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpecialItemRegistryTest {
    private final SpecialItemRegistry registry = new SpecialItemRegistry();

    @Test
    void registersExactShopAndLegendaryLayouts() {
        assertEquals(16, registry.shopItems().size());
        assertEquals(21, registry.catalogue().size());
        assertEquals(10, registry.require(
                SpecialItemId.HELMET_OF_EXTINGUISHMENT).shopSlot().orElseThrow());
        assertEquals(42, registry.require(
                SpecialItemId.SPLASH_POTION_OF_POISON).shopSlot().orElseThrow());
        assertEquals(10, registry.require(
                SpecialItemId.ANCESTRAL_KEYSTONE).catalogueSlot().orElseThrow());
        assertEquals(34, registry.require(
                SpecialItemId.WITHERED_RETRIBUTION).catalogueSlot().orElseThrow());
    }

    @Test
    void activePoolsAreExactAndExcludeInactiveSources() {
        assertEquals(List.of(
                SpecialItemId.CROWN_OF_THE_WITHERED,
                SpecialItemId.DOOMCARVER,
                SpecialItemId.REAPERS_SCYTHE,
                SpecialItemId.WITHER_SHOT,
                SpecialItemId.WITHERED_RETRIBUTION),
                registry.pool(BossType.THE_WITHER));
        assertEquals(5, registry.pool(BossType.CELARIEL).size());
        assertEquals(4, registry.pool(BossType.FIRWEN).size());
        for (List<SpecialItemId> pool : registry.pools().values()) {
            assertFalse(pool.contains(SpecialItemId.ANCESTRAL_KEYSTONE));
            assertFalse(pool.contains(SpecialItemId.DETONATORS_MARK));
        }
        assertFalse(registry.require(
                SpecialItemId.ANCESTRAL_KEYSTONE).source().active());
        assertTrue(registry.require(
                SpecialItemId.FIRWENS_FURY).source().active());
    }

    @Test
    void exactlyThreeStableBossesCanOwnPools() {
        assertEquals(List.of(BossType.THE_WITHER, BossType.CELARIEL, BossType.FIRWEN),
                List.of(BossType.values()));
        assertEquals(3, registry.pools().size());
    }
}
