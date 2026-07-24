package me.jadehypixel.annihilation.classes.impl.defender;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.EquipmentPosition;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefenderClassTest {
    @Test
    void exposesCurrentMetadataLoadoutAndSources() {
        DefenderClass defender = new DefenderClass();

        assertEquals(OfficialClassIds.DEFENDER, defender.metadata().id());
        assertEquals("minecraft:prismarine_shard", defender.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, defender.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(4),
                defender.loadout().require(DefenderClass.GUARDIANS_WARP).defaultPosition());
        assertEquals(new InventoryPosition(5),
                defender.loadout().require(DefenderClass.ALERT_ITEM).defaultPosition());
        assertEquals(new EquipmentPosition(EquipmentPosition.EquipmentSlot.CHEST),
                defender.loadout().entries().stream()
                        .filter(entry -> entry.item().materialKey()
                                .equals("minecraft:chainmail_chestplate"))
                        .findFirst()
                        .orElseThrow()
                        .defaultPosition());
        assertEquals(11, defender.loadout().entries().size());
        assertTrue(defender.legacyItemIdAliases().isEmpty());
        assertTrue(defender.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("oldid=97216")));
    }
}
