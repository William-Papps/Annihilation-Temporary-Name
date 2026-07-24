package me.jadehypixel.annihilation.classes.impl.bloodmage;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BloodmageClassTest {
    @Test
    void exposesCurrentMetadataAndDocumentedSpecialItems() {
        BloodmageClass bloodmage = new BloodmageClass();

        assertEquals(OfficialClassIds.BLOODMAGE, bloodmage.metadata().id());
        assertEquals("minecraft:fermented_spider_eye", bloodmage.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, bloodmage.metadata().unlockRequirement()).cost());
        assertEquals("minecraft:stone_sword",
                bloodmage.loadout().require(ClassItemId.of(
                        OfficialClassIds.BLOODMAGE, "sword")).item().materialKey());
        assertEquals(new InventoryPosition(4),
                bloodmage.loadout().require(BloodmageClass.CORRUPT).defaultPosition());
        assertEquals("minecraft:fermented_spider_eye",
                bloodmage.loadout().require(BloodmageClass.CORRUPT).item().materialKey());
        assertEquals(new InventoryPosition(5), bloodmage.loadout()
                .require(BloodmageClass.BLOODCURSED_TERRAFORM).defaultPosition());
        assertEquals("minecraft:crimson_hyphae", bloodmage.loadout()
                .require(BloodmageClass.BLOODCURSED_TERRAFORM).item().materialKey());
        assertEquals(11, bloodmage.loadout().entries().size());
        assertTrue(bloodmage.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().endsWith("/Bloodmage")));
        assertTrue(bloodmage.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("420664")));
        assertTrue(bloodmage.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("431767")));
    }
}
