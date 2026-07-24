package me.jadehypixel.annihilation.classes.impl.neptune;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NeptuneClassTest {
    @Test
    void exposesCurrentMetadataLoadoutAndOfficialSources() {
        NeptuneClass neptune = new NeptuneClass();

        assertEquals(OfficialClassIds.NEPTUNE, neptune.metadata().id());
        assertEquals("minecraft:ice", neptune.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, neptune.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(4),
                neptune.loadout().require(NeptuneClass.GROUND_FREEZE).defaultPosition());
        assertEquals(new InventoryPosition(5),
                neptune.loadout().require(NeptuneClass.TIDEBRINGER).defaultPosition());
        assertEquals(new InventoryPosition(6),
                neptune.loadout().require(NeptuneClass.LILY_PADS).defaultPosition());
        assertEquals(10,
                neptune.loadout().require(NeptuneClass.LILY_PADS).item().amount());
        assertEquals(12, neptune.loadout().entries().size());
        assertTrue(neptune.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().endsWith("/Neptune")));
        assertTrue(neptune.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("432382")));
    }
}
