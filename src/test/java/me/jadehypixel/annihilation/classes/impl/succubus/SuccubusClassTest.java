package me.jadehypixel.annihilation.classes.impl.succubus;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.item.ItemHand;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class SuccubusClassTest {
    @Test
    void exposesOfficialPurchaseRedDyeAndBothHandPolicy() {
        SuccubusClass succubus = new SuccubusClass();

        assertEquals(OfficialClassIds.SUCCUBUS, succubus.metadata().id());
        assertEquals("minecraft:red_dye", succubus.metadata().iconKey());
        XpPurchase unlock = assertInstanceOf(
                XpPurchase.class, succubus.metadata().unlockRequirement());
        assertEquals(15_000, unlock.cost());
        assertEquals("minecraft:red_dye", succubus.loadout()
                .require(SuccubusClass.LIFE_DRAIN).item().materialKey());
        assertEquals(new InventoryPosition(4), succubus.loadout()
                .require(SuccubusClass.LIFE_DRAIN).defaultPosition());
        assertEquals(
                java.util.Set.of(ItemHand.MAIN_HAND, ItemHand.OFF_HAND),
                succubus.loadout().require(SuccubusClass.LIFE_DRAIN)
                        .item().policy().usableHands());
        assertEquals(10, succubus.loadout().entries().size());
    }
}
