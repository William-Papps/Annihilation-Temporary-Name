package me.jadehypixel.annihilation.classes.impl.enchanter;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnchanterClassTest {
    @Test
    void exposesCurrentMetadataLoadoutAndSources() {
        EnchanterClass enchanter = new EnchanterClass();

        assertEquals(OfficialClassIds.ENCHANTER, enchanter.metadata().id());
        assertEquals("minecraft:enchanting_table", enchanter.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, enchanter.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(3),
                enchanter.loadout().require(EnchanterClass.INTENSIFIER).defaultPosition());
        assertEquals("minecraft:golden_sword",
                enchanter.loadout().entries().stream()
                        .filter(entry -> entry.defaultPosition().equals(new InventoryPosition(0)))
                        .findFirst()
                        .orElseThrow()
                        .item()
                        .materialKey());
        assertEquals(9, enchanter.loadout().entries().size());
        assertTrue(enchanter.legacyItemIdAliases().isEmpty());
        assertTrue(enchanter.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("oldid=100960")));
    }
}
