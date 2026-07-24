package me.jadehypixel.annihilation.classes.impl.swapper;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class SwapperClassTest {
    @Test
    void exposesOfficialPurchaseCatDiscAndCompleteStarterLoadout() {
        SwapperClass swapper = new SwapperClass();

        assertEquals(OfficialClassIds.SWAPPER, swapper.metadata().id());
        assertEquals("minecraft:music_disc_cat", swapper.metadata().iconKey());
        XpPurchase unlock = assertInstanceOf(
                XpPurchase.class, swapper.metadata().unlockRequirement());
        assertEquals(15_000, unlock.cost());
        assertEquals("minecraft:music_disc_cat", swapper.loadout()
                .require(SwapperClass.SWAPPER).item().materialKey());
        assertEquals(new InventoryPosition(4), swapper.loadout()
                .require(SwapperClass.SWAPPER).defaultPosition());
        assertEquals(10, swapper.loadout().entries().size());
    }
}
