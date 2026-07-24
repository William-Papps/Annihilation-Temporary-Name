package me.jadehypixel.annihilation.classes.impl.immobilizer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class ImmobilizerClassTest {
    @Test
    void exposesSelectedPurchaseIconAndStarterLoadout() {
        ImmobilizerClass immobilizer = new ImmobilizerClass();

        assertEquals(OfficialClassIds.IMMOBILIZER, immobilizer.metadata().id());
        assertEquals("minecraft:slime_ball", immobilizer.metadata().iconKey());
        XpPurchase unlock = assertInstanceOf(
                XpPurchase.class, immobilizer.metadata().unlockRequirement());
        assertEquals(15_000, unlock.cost());
        assertEquals("minecraft:slime_ball", immobilizer.loadout()
                .require(ImmobilizerClass.IMMOBILIZER).item().materialKey());
        assertEquals(new InventoryPosition(4), immobilizer.loadout()
                .require(ImmobilizerClass.IMMOBILIZER).defaultPosition());
        assertEquals(10, immobilizer.loadout().entries().size());
    }
}
