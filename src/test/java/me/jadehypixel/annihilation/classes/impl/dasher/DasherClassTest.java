package me.jadehypixel.annihilation.classes.impl.dasher;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class DasherClassTest {
    @Test
    void exposesCurrentPurchaseMetadataAndPurpleDyeLoadout() {
        DasherClass dasher = new DasherClass();

        assertEquals(OfficialClassIds.DASHER, dasher.metadata().id());
        assertEquals("minecraft:purple_dye", dasher.metadata().iconKey());
        XpPurchase unlock = assertInstanceOf(
                XpPurchase.class, dasher.metadata().unlockRequirement());
        assertEquals(15_000, unlock.cost());
        assertEquals("minecraft:purple_dye", dasher.loadout().require(
                DasherClass.BLINK).item().materialKey());
        assertEquals(new InventoryPosition(4), dasher.loadout().require(
                DasherClass.BLINK).defaultPosition());
        assertEquals(10, dasher.loadout().entries().size());
    }
}
