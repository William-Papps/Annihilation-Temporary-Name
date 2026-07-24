package me.jadehypixel.annihilation.classes.impl.vampire;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class VampireClassTest {
    @Test
    void exposesCurrentPurchaseMetadataAndCompleteStarterLoadout() {
        VampireClass vampire = new VampireClass();

        assertEquals(OfficialClassIds.VAMPIRE, vampire.metadata().id());
        assertEquals("minecraft:music_disc_blocks", vampire.metadata().iconKey());
        XpPurchase unlock = assertInstanceOf(
                XpPurchase.class, vampire.metadata().unlockRequirement());
        assertEquals(15_000, unlock.cost());
        assertEquals("minecraft:stone_sword", vampire.loadout()
                .require(ClassItemId.of(OfficialClassIds.VAMPIRE, "sword"))
                .item().materialKey());
        assertEquals("minecraft:night_vision", vampire.loadout()
                .require(ClassItemId.of(OfficialClassIds.VAMPIRE, "night_vision"))
                .item().potion().orElseThrow().potionTypeKey());
        assertEquals(new InventoryPosition(5), vampire.loadout()
                .require(VampireClass.BLOOD_SENSE).defaultPosition());
        assertEquals("minecraft:black_dye", vampire.loadout()
                .require(VampireClass.INSIDIOUS_DISPATCH).item().materialKey());
        assertEquals(12, vampire.loadout().entries().size());
    }
}
