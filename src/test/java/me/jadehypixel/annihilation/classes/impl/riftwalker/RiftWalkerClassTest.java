package me.jadehypixel.annihilation.classes.impl.riftwalker;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiftWalkerClassTest {
    @Test
    void exposesCurrentMetadataLoadoutAndOfficialSources() {
        RiftWalkerClass riftWalker = new RiftWalkerClass();

        assertEquals(OfficialClassIds.RIFT_WALKER, riftWalker.metadata().id());
        assertEquals("minecraft:blaze_rod", riftWalker.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, riftWalker.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(4),
                riftWalker.loadout().require(RiftWalkerClass.RIFT_OPENER).defaultPosition());
        assertEquals(10, riftWalker.loadout().entries().size());
        assertTrue(riftWalker.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().endsWith("/Rift_Walker")));
        assertTrue(riftWalker.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("431767")));
    }
}
