package me.jadehypixel.annihilation.classes.impl.scout;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.RankOrPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class ScoutClassTest {
    @Test
    void exposesOfficialUnlockIconGoldenSwordAndGrapple() {
        ScoutClass scout = new ScoutClass();

        assertEquals(OfficialClassIds.SCOUT, scout.metadata().id());
        assertEquals("minecraft:fishing_rod", scout.metadata().iconKey());
        RankOrPurchase unlock = assertInstanceOf(
                RankOrPurchase.class, scout.metadata().unlockRequirement());
        assertEquals(50_000, unlock.requiredPoints());
        assertEquals(15_000, unlock.cost());

        var sword = scout.loadout().require(
                ClassItemId.of(OfficialClassIds.SCOUT, "sword"));
        assertEquals("minecraft:golden_sword", sword.item().materialKey());
        assertEquals(new InventoryPosition(0), sword.defaultPosition());
        var grapple = scout.loadout().require(ScoutClass.GRAPPLE);
        assertEquals("minecraft:fishing_rod", grapple.item().materialKey());
        assertEquals(new InventoryPosition(4), grapple.defaultPosition());
        assertFalse(grapple.item().unbreakable());
        assertEquals(10, scout.loadout().entries().size());
    }
}
