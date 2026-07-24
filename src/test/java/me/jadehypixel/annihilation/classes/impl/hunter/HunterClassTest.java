package me.jadehypixel.annihilation.classes.impl.hunter;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HunterClassTest {
    @Test
    void exposesCurrentMetadataLoadoutAndOfficialResearchTrail() {
        HunterClass hunter = new HunterClass();

        assertEquals(OfficialClassIds.HUNTER, hunter.metadata().id());
        assertEquals("minecraft:lead", hunter.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, hunter.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(4),
                hunter.loadout().require(HunterClass.TRAP_SNARE).defaultPosition());
        assertEquals("minecraft:lead",
                hunter.loadout().require(HunterClass.TRAP_SNARE).item().materialKey());
        assertEquals(new InventoryPosition(5),
                hunter.loadout().require(HunterClass.FLURRY).defaultPosition());
        assertEquals("minecraft:shulker_shell",
                hunter.loadout().require(HunterClass.FLURRY).item().materialKey());
        assertEquals(11, hunter.loadout().entries().size());
        assertTrue(hunter.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().endsWith("/Hunter")));
        assertTrue(hunter.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("378994")));
        assertTrue(hunter.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("412894")));
    }
}
