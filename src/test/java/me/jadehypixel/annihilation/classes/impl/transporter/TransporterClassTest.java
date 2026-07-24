package me.jadehypixel.annihilation.classes.impl.transporter;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransporterClassTest {
    @Test
    void exposesCurrentMetadataLoadoutSourcesAndLegacyAlias() {
        TransporterClass transporter = new TransporterClass();

        assertEquals(OfficialClassIds.TRANSPORTER, transporter.metadata().id());
        assertEquals("minecraft:quartz", transporter.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, transporter.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(4),
                transporter.loadout().require(TransporterClass.PORTAL_MAKER)
                        .defaultPosition());
        assertTrue(transporter.loadout().require(TransporterClass.PORTAL_MAKER)
                .item().policy().soulbound());
        assertEquals("portal_maker",
                transporter.legacyItemIdAliases().get("portal_quartz"));
        assertEquals(10, transporter.loadout().entries().size());
        assertTrue(transporter.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("oldid=100204")));
    }
}
