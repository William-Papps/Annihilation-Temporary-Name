package me.jadehypixel.annihilation.classes.impl.berserker;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class BerserkerClassTest {
    @Test
    void exposesOfficialPurchaseIconAndCurrentIndexedLoadout() {
        BerserkerClass berserker = new BerserkerClass();

        assertEquals(OfficialClassIds.BERSERKER, berserker.metadata().id());
        assertEquals("minecraft:chainmail_chestplate", berserker.metadata().iconKey());
        XpPurchase unlock = assertInstanceOf(
                XpPurchase.class, berserker.metadata().unlockRequirement());
        assertEquals(15_000, unlock.cost());
        assertEquals("minecraft:stone_sword", berserker.loadout()
                .require(ClassItemId.of(OfficialClassIds.BERSERKER, "sword"))
                .item().materialKey());
        assertEquals(new InventoryPosition(3), berserker.loadout()
                .require(BerserkerClass.UNBREAKABLE_WILL).defaultPosition());
        assertFalse(berserker.loadout().find(
                ClassItemId.of(OfficialClassIds.BERSERKER, "shovel")).isPresent());
        assertFalse(berserker.loadout().find(
                ClassItemId.of(OfficialClassIds.BERSERKER, "healing_potion")).isPresent());
        assertEquals(9, berserker.loadout().entries().size());
    }
}
