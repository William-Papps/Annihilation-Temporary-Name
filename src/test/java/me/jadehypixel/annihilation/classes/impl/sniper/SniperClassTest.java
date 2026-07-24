package me.jadehypixel.annihilation.classes.impl.sniper;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SniperClassTest {
    @Test
    void exposesCurrentMetadataLoadoutAndOfficialSources() {
        SniperClass sniper = new SniperClass();

        assertEquals(OfficialClassIds.SNIPER, sniper.metadata().id());
        assertEquals("minecraft:arrow", sniper.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, sniper.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(4),
                sniper.loadout().require(SniperClass.COMPOUND_BOW).defaultPosition());
        assertEquals(new InventoryPosition(5),
                sniper.loadout().require(SniperClass.ARROWS).defaultPosition());
        assertEquals(32, sniper.loadout().require(SniperClass.ARROWS).item().amount());
        assertEquals(11, sniper.loadout().entries().size());
        assertTrue(sniper.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().endsWith("/Sniper")));
        assertTrue(sniper.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("373123")));
        assertTrue(sniper.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("399721")));
        assertTrue(sniper.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("410923")));
    }
}
