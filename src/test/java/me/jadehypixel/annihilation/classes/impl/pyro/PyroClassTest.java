package me.jadehypixel.annihilation.classes.impl.pyro;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class PyroClassTest {
    @Test
    void exposesOfficialPurchaseMetadataAndLoadout() {
        PyroClass pyro = new PyroClass();

        assertEquals(OfficialClassIds.PYRO, pyro.metadata().id());
        assertEquals("minecraft:fire_charge", pyro.metadata().iconKey());
        XpPurchase unlock = assertInstanceOf(
                XpPurchase.class, pyro.metadata().unlockRequirement());
        assertEquals(15_000, unlock.cost());

        var sword = pyro.loadout().require(ClassItemId.of(OfficialClassIds.PYRO, "sword"));
        assertEquals("minecraft:stone_sword", sword.item().materialKey());
        assertEquals(new InventoryPosition(0), sword.defaultPosition());
        var firestorm = pyro.loadout().require(PyroClass.FIRESTORM);
        assertEquals("minecraft:fire_charge", firestorm.item().materialKey());
        assertEquals(new InventoryPosition(4), firestorm.defaultPosition());
        var potion = pyro.loadout().require(
                ClassItemId.of(OfficialClassIds.PYRO, "healing_potion"));
        assertEquals("minecraft:healing", potion.item().potion().orElseThrow().potionTypeKey());
        assertEquals(new InventoryPosition(5), potion.defaultPosition());
        assertEquals(11, pyro.loadout().entries().size());
    }
}
