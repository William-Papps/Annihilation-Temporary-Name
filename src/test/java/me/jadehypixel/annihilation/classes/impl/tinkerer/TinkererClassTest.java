package me.jadehypixel.annihilation.classes.impl.tinkerer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TinkererClassTest {
    @Test
    void exposesCurrentMetadataLoadoutAndLegacyLayoutAliases() {
        TinkererClass tinkerer = new TinkererClass();

        assertEquals(OfficialClassIds.TINKERER, tinkerer.metadata().id());
        assertEquals("minecraft:redstone_block", tinkerer.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, tinkerer.metadata().unlockRequirement()).cost());
        assertEquals("minecraft:stone_sword",
                tinkerer.loadout().require(me.jadehypixel.annihilation.classes.item.ClassItemId
                        .of(OfficialClassIds.TINKERER, "sword")).item().materialKey());
        assertEquals(new InventoryPosition(4),
                tinkerer.loadout().require(TinkererClass.SPEED_PAD).defaultPosition());
        assertEquals(new InventoryPosition(5),
                tinkerer.loadout().require(TinkererClass.HASTE_PAD).defaultPosition());
        assertEquals(10, tinkerer.loadout().require(TinkererClass.BOOKS).item().amount());
        assertTrue(tinkerer.loadout().require(TinkererClass.BOOKS).item().policy().soulbound());
        assertEquals("books", tinkerer.legacyItemIdAliases().get("tinker_books"));
        assertEquals(12, tinkerer.loadout().entries().size());
    }
}
