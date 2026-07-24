package me.jadehypixel.annihilation.classes.impl.spy;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpyClassTest {
    @Test
    void exposesCurrentMetadataAndOfficialStarterStrip() {
        SpyClass spy = new SpyClass();

        assertEquals(OfficialClassIds.SPY, spy.metadata().id());
        assertEquals("minecraft:potion", spy.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, spy.metadata().unlockRequirement()).cost());
        assertEquals("minecraft:golden_sword", spy.loadout().require(
                ClassItemId.of(OfficialClassIds.SPY, "golden_sword")).item().materialKey());
        assertEquals(new InventoryPosition(3), spy.loadout().require(SpyClass.FLEE).defaultPosition());
        assertEquals("minecraft:sugar", spy.loadout().require(SpyClass.FLEE).item().materialKey());
        assertFalse(spy.loadout().find(
                ClassItemId.of(OfficialClassIds.SPY, "shovel")).isPresent());
        assertEquals(9, spy.loadout().entries().size());
        assertTrue(spy.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().endsWith("/Spy")));
        assertTrue(spy.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("432382")));
    }
}
