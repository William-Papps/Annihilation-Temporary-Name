package me.jadehypixel.annihilation.classes.impl.farmer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FarmerClassTest {
    @Test
    void exposesCurrentMetadataLoadoutAndOfficialSources() {
        FarmerClass farmer = new FarmerClass();

        assertEquals(OfficialClassIds.FARMER, farmer.metadata().id());
        assertEquals("minecraft:golden_carrot", farmer.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, farmer.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(4),
                farmer.loadout().require(FarmerClass.FAMINE).defaultPosition());
        assertEquals(new InventoryPosition(5),
                farmer.loadout().require(FarmerClass.FEAST).defaultPosition());
        assertEquals(new InventoryPosition(9),
                farmer.loadout().require(FarmerClass.CHEST).defaultPosition());
        assertEquals(14, farmer.loadout().entries().size());
        assertTrue(farmer.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("oldid=100966")));
        assertTrue(farmer.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("399721")));
    }
}
