package me.jadehypixel.annihilation.classes.impl.thor;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class ThorClassTest {
    @Test
    void exposesOfficialPurchaseMetadataAndExactPicturedToolSlots() {
        ThorClass thor = new ThorClass();

        assertEquals(OfficialClassIds.THOR, thor.metadata().id());
        assertEquals("minecraft:golden_axe", thor.metadata().iconKey());
        XpPurchase unlock = assertInstanceOf(
                XpPurchase.class, thor.metadata().unlockRequirement());
        assertEquals(15_000, unlock.cost());

        var hammer = thor.loadout().require(ThorClass.HAMMER);
        assertEquals("minecraft:golden_axe", hammer.item().materialKey());
        assertEquals(new InventoryPosition(3), hammer.defaultPosition());
        assertEquals(10, hammer.item().enchantments().get("minecraft:unbreaking"));
        assertEquals(1, hammer.item().enchantments().get("minecraft:knockback"));
        assertFalse(thor.loadout().find(
                ClassItemId.of(OfficialClassIds.THOR, "shovel")).isPresent());
        assertEquals(9, thor.loadout().entries().size());
    }
}
