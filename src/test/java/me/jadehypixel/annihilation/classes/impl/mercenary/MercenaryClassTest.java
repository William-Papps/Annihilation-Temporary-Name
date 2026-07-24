package me.jadehypixel.annihilation.classes.impl.mercenary;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.EquipmentPosition;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.RankOrPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class MercenaryClassTest {
    @Test
    void exposesOfficialUnlockIconChainHelmetAndMark() {
        MercenaryClass mercenary = new MercenaryClass();

        assertEquals(OfficialClassIds.MERCENARY, mercenary.metadata().id());
        assertEquals("minecraft:skeleton_skull", mercenary.metadata().iconKey());
        RankOrPurchase unlock = assertInstanceOf(
                RankOrPurchase.class, mercenary.metadata().unlockRequirement());
        assertEquals(20_000, unlock.requiredPoints());
        assertEquals(15_000, unlock.cost());

        var helmet = mercenary.loadout().require(item("helmet"));
        assertEquals("minecraft:chainmail_helmet", helmet.item().materialKey());
        assertEquals(new EquipmentPosition(EquipmentPosition.EquipmentSlot.HEAD),
                helmet.defaultPosition());
        var mark = mercenary.loadout().require(MercenaryClass.MARK);
        assertEquals("minecraft:skeleton_skull", mark.item().materialKey());
        assertEquals(new InventoryPosition(4), mark.defaultPosition());
        assertEquals(10, mercenary.loadout().entries().size());
    }

    private static ClassItemId item(String itemId) {
        return ClassItemId.of(OfficialClassIds.MERCENARY, itemId);
    }
}
