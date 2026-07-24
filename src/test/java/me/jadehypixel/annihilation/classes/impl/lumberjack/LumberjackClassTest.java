package me.jadehypixel.annihilation.classes.impl.lumberjack;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class LumberjackClassTest {
    @Test
    void exposesOfficialPurchaseMetadataAndLoadout() {
        LumberjackClass lumberjack = new LumberjackClass();

        assertEquals(OfficialClassIds.LUMBERJACK, lumberjack.metadata().id());
        assertEquals("minecraft:stone_axe", lumberjack.metadata().iconKey());
        XpPurchase unlock = assertInstanceOf(
                XpPurchase.class, lumberjack.metadata().unlockRequirement());
        assertEquals(15_000, unlock.cost());

        var axe = lumberjack.loadout().require(LumberjackClass.AXE);
        assertEquals("minecraft:stone_axe", axe.item().materialKey());
        assertEquals(1, axe.item().enchantments().get("minecraft:efficiency"));
        assertEquals(new InventoryPosition(2), axe.defaultPosition());

        var bruteForce = lumberjack.loadout().require(LumberjackClass.BRUTE_FORCE);
        assertEquals("minecraft:bricks", bruteForce.item().materialKey());
        assertEquals(new InventoryPosition(4), bruteForce.defaultPosition());
        assertEquals(10, lumberjack.loadout().entries().size());
    }
}
