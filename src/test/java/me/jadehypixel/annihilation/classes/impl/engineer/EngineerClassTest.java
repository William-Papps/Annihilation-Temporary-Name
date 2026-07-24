package me.jadehypixel.annihilation.classes.impl.engineer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EngineerClassTest {
    @Test
    void exposesCurrentMetadataAndThreeItemStarterStrip() {
        EngineerClass engineer = new EngineerClass();

        assertEquals(OfficialClassIds.ENGINEER, engineer.metadata().id());
        assertEquals("minecraft:tnt", engineer.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, engineer.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(1),
                engineer.loadout().require(EngineerClass.BUNKER_BUSTER).defaultPosition());
        assertEquals("minecraft:tnt",
                engineer.loadout().require(EngineerClass.BUNKER_BUSTER).item().materialKey());
        assertEquals(new InventoryPosition(2),
                engineer.loadout().require(EngineerClass.EVERTOOL).defaultPosition());
        assertTrue(engineer.loadout().require(EngineerClass.EVERTOOL).item().unbreakable());
        assertEquals(8, engineer.loadout().entries().size());
        assertTrue(engineer.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().endsWith("/Engineer")));
        assertTrue(engineer.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("378994")));
        assertTrue(engineer.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("398344")));
    }
}
