package me.jadehypixel.annihilation.classes.impl.assassin;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class AssassinClassTest {
    @Test
    void exposesOfficialPurchaseIconAndStarterLoadout() {
        AssassinClass assassin = new AssassinClass();

        assertEquals(OfficialClassIds.ASSASSIN, assassin.metadata().id());
        assertEquals("minecraft:potion", assassin.metadata().iconKey());
        XpPurchase unlock = assertInstanceOf(
                XpPurchase.class, assassin.metadata().unlockRequirement());
        assertEquals(15_000, unlock.cost());
        assertEquals("minecraft:feather", assassin.loadout()
                .require(AssassinClass.LEAP).item().materialKey());
        assertEquals(new InventoryPosition(4), assassin.loadout()
                .require(AssassinClass.LEAP).defaultPosition());
        assertEquals(10, assassin.loadout().entries().size());
    }
}
