package me.jadehypixel.annihilation.classes.impl.alchemist;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.RankOrPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlchemistClassTest {
    @Test
    void exposesOfficialUnlockIconAndStarterItems() {
        AlchemistClass alchemist = new AlchemistClass();

        assertEquals(OfficialClassIds.ALCHEMIST, alchemist.metadata().id());
        assertEquals("minecraft:brewing_stand", alchemist.metadata().iconKey());
        RankOrPurchase unlock = assertInstanceOf(
                RankOrPurchase.class, alchemist.metadata().unlockRequirement());
        assertEquals(5_000, unlock.requiredPoints());
        assertEquals(15_000, unlock.cost());

        var stand = alchemist.loadout().require(AlchemistClass.BREWING_STAND);
        assertEquals("minecraft:brewing_stand", stand.item().materialKey());
        assertEquals(new InventoryPosition(4), stand.defaultPosition());
        assertTrue(stand.item().policy().soulbound());
        var tome = alchemist.loadout().require(AlchemistClass.TOME);
        assertEquals("minecraft:enchanted_book", tome.item().materialKey());
        assertEquals(new InventoryPosition(5), tome.defaultPosition());
        assertEquals(11, alchemist.loadout().entries().size());
    }
}
