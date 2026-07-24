package me.jadehypixel.annihilation.classes.impl.acrobat;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class AcrobatClassTest {
    @Test
    void exposesOfficialPurchaseIconBowAndSixArrows() {
        AcrobatClass acrobat = new AcrobatClass();

        assertEquals(OfficialClassIds.ACROBAT, acrobat.metadata().id());
        assertEquals("minecraft:feather", acrobat.metadata().iconKey());
        XpPurchase unlock = assertInstanceOf(
                XpPurchase.class, acrobat.metadata().unlockRequirement());
        assertEquals(15_000, unlock.cost());

        var bow = acrobat.loadout().require(
                ClassItemId.of(OfficialClassIds.ACROBAT, "bow"));
        assertEquals("minecraft:bow", bow.item().materialKey());
        assertEquals(new InventoryPosition(4), bow.defaultPosition());
        var arrows = acrobat.loadout().require(
                ClassItemId.of(OfficialClassIds.ACROBAT, "arrows"));
        assertEquals("minecraft:arrow", arrows.item().materialKey());
        assertEquals(6, arrows.item().amount());
        assertEquals(new InventoryPosition(5), arrows.defaultPosition());
        assertEquals(11, acrobat.loadout().entries().size());
    }
}
