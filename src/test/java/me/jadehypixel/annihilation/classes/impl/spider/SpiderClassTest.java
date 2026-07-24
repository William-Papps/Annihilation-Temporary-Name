package me.jadehypixel.annihilation.classes.impl.spider;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpiderClassTest {
    @Test
    void exposesCurrentMetadataLoadoutAndOfficialSources() {
        SpiderClass spider = new SpiderClass();

        assertEquals(OfficialClassIds.SPIDER, spider.metadata().id());
        assertEquals("minecraft:cobweb", spider.metadata().iconKey());
        assertEquals(15_000, assertInstanceOf(
                XpPurchase.class, spider.metadata().unlockRequirement()).cost());
        assertEquals(new InventoryPosition(4),
                spider.loadout().require(SpiderClass.WALL_CLIMB).defaultPosition());
        assertEquals(new InventoryPosition(5),
                spider.loadout().require(SpiderClass.WEB).defaultPosition());
        assertEquals("Wall Cimb",
                spider.loadout().require(SpiderClass.WALL_CLIMB).item().displayName());
        assertEquals(5, spider.loadout().require(SpiderClass.WEB).item().amount());
        assertEquals(11, spider.loadout().entries().size());
        assertTrue(spider.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().endsWith("/Spider")));
        assertTrue(spider.metadata().sources().stream()
                .anyMatch(source -> source.uri().toString().contains("420664")));
    }
}
