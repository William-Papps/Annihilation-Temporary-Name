package me.jadehypixel.annihilation.classes.impl.robinhood;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RobinHoodClassTest {
    @Test
    void exposesCurrentMetadataLoadoutAndOfficialSources() {
        RobinHoodClass robinHood = new RobinHoodClass();

        assertEquals(OfficialClassIds.ROBIN_HOOD, robinHood.metadata().id());
        assertEquals("minecraft:leather_horse_armor", robinHood.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, robinHood.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(4),
                robinHood.loadout().require(RobinHoodClass.STEED).defaultPosition());
        assertEquals(new InventoryPosition(5),
                robinHood.loadout().require(RobinHoodClass.AERIAL_AGILITY).defaultPosition());
        assertEquals(11, robinHood.loadout().entries().size());
        assertTrue(robinHood.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().endsWith("/Robin_Hood")));
        assertTrue(robinHood.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("420664")));
    }
}
