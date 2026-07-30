package me.jadehypixel.annihilation.classes.impl.bard;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BardClassTest {
    @Test
    void exposesCurrentMetadataLoadoutSourcesAndLegacyAlias() {
        BardClass bard = new BardClass();

        assertEquals(OfficialClassIds.BARD, bard.metadata().id());
        assertEquals("minecraft:jukebox", bard.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, bard.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(3),
                bard.loadout().require(BardClass.BUFFBOX).defaultPosition());
        assertTrue(bard.loadout().require(BardClass.BUFFBOX)
                .item().policy().soulbound());
        assertEquals("minecraft:ender_eye",
                bard.loadout().require(BardClass.RECALL).item().materialKey());
        assertEquals(new InventoryPosition(4),
                bard.loadout().require(BardClass.RECALL).defaultPosition());
        assertTrue(bard.legacyItemIdAliases().isEmpty());
        assertEquals(10, bard.loadout().entries().size());
        assertTrue(bard.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("oldid=93949")));
    }
}
