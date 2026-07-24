package me.jadehypixel.annihilation.classes.impl.scorpio;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class ScorpioClassTest {
    @Test
    void exposesOfficialPurchaseHookAndCompleteStarterLoadout() {
        ScorpioClass scorpio = new ScorpioClass();

        assertEquals(OfficialClassIds.SCORPIO, scorpio.metadata().id());
        assertEquals("minecraft:nether_star", scorpio.metadata().iconKey());
        XpPurchase unlock = assertInstanceOf(
                XpPurchase.class, scorpio.metadata().unlockRequirement());
        assertEquals(15_000, unlock.cost());
        assertEquals("minecraft:nether_star", scorpio.loadout()
                .require(ScorpioClass.HOOK).item().materialKey());
        assertEquals(new InventoryPosition(4), scorpio.loadout()
                .require(ScorpioClass.HOOK).defaultPosition());
        assertEquals("minecraft:stone_sword", scorpio.loadout()
                .require(ClassItemId.of(OfficialClassIds.SCORPIO, "sword"))
                .item().materialKey());
        assertEquals(10, scorpio.loadout().entries().size());
    }
}
