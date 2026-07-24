package me.jadehypixel.annihilation.classes.impl.tank;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.EquipmentPosition;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TankClassTest {
    @Test
    void exposesCurrentMetadataLoadoutAndOfficialSources() {
        TankClass tank = new TankClass();

        assertEquals(OfficialClassIds.TANK, tank.metadata().id());
        assertEquals("minecraft:shield", tank.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, tank.metadata().unlockRequirement()).cost());
        assertEquals(new EquipmentPosition(EquipmentPosition.EquipmentSlot.OFF_HAND),
                tank.loadout().require(TankClass.DEFENSIVE_SHIELD).defaultPosition());
        assertEquals(new InventoryPosition(4),
                tank.loadout().require(TankClass.SHIELD_CHARGE).defaultPosition());
        assertEquals("minecraft:stone_sword", tank.loadout()
                .require(me.jadehypixel.annihilation.classes.item.ClassItemId.of(
                        OfficialClassIds.TANK, "sword"))
                .item().materialKey());
        assertEquals(11, tank.loadout().entries().size());
        assertTrue(tank.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().endsWith("/Tank")));
        assertTrue(tank.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("415696")));
        assertTrue(tank.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("420664")));
    }
}
