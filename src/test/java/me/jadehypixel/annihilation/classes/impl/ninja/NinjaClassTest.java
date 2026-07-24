package me.jadehypixel.annihilation.classes.impl.ninja;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NinjaClassTest {
    @Test
    void exposesCurrentMetadataExactSpecialLoadoutAndResearchSources() {
        NinjaClass ninja = new NinjaClass();

        assertEquals(OfficialClassIds.NINJA, ninja.metadata().id());
        assertEquals("minecraft:firework_star", ninja.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, ninja.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(3),
                ninja.loadout().require(NinjaClass.SMOKE_BOMB).defaultPosition());
        assertEquals(new InventoryPosition(4),
                ninja.loadout().require(NinjaClass.SHURIKEN).defaultPosition());
        assertEquals(4, ninja.loadout().require(NinjaClass.SHURIKEN).item().amount());
        assertEquals(new InventoryPosition(5),
                ninja.loadout().require(NinjaClass.MASTERFUL_ASCENSION).defaultPosition());
        assertEquals(11, ninja.loadout().entries().size());
        assertFalse(ninja.loadout().entries().stream()
                .anyMatch(entry -> entry.item().id().itemId().equals("shovel")));
        assertTrue(ninja.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().endsWith("/Ninja")));
        assertTrue(ninja.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("398344")));
        assertTrue(ninja.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("420664")));
        assertTrue(ninja.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("anni-ja")));
    }
}
