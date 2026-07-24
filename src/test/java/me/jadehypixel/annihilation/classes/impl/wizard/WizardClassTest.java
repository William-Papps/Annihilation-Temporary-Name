package me.jadehypixel.annihilation.classes.impl.wizard;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WizardClassTest {
    @Test
    void exposesCurrentMetadataOfficialSourcesAndStarterStrip() {
        WizardClass wizard = new WizardClass();

        assertEquals(OfficialClassIds.WIZARD, wizard.metadata().id());
        assertEquals("minecraft:stick", wizard.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, wizard.metadata().unlockRequirement()).cost());
        assertEquals("minecraft:stick", wizard.loadout().require(WizardClass.WAND)
                .item().materialKey());
        assertEquals(new InventoryPosition(0), wizard.loadout().require(WizardClass.WAND)
                .defaultPosition());
        assertEquals("minecraft:enchanted_book", wizard.loadout().require(WizardClass.SPELLBOOK)
                .item().materialKey());
        assertEquals(new InventoryPosition(1), wizard.loadout().require(WizardClass.SPELLBOOK)
                .defaultPosition());
        assertEquals(new InventoryPosition(5), wizard.loadout().require(
                ClassItemId.of(OfficialClassIds.WIZARD, "shovel")).defaultPosition());
        assertEquals(11, wizard.loadout().entries().size());
        assertTrue(wizard.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("oldid=101041")));
        assertTrue(wizard.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("420664")));
        assertTrue(wizard.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("422302")));
    }
}
