package me.jadehypixel.annihilation.classes.impl.archer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.RankUnlock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class ArcherClassTest {
    @Test
    void exposesCurrentOfficialMetadataAndStarterItems() {
        ArcherClass archer = new ArcherClass();

        assertEquals(OfficialClassIds.ARCHER, archer.metadata().id());
        assertEquals(500, assertInstanceOf(
                RankUnlock.class, archer.metadata().unlockRequirement()).requiredPoints());
        assertEquals(1, archer.loadout().require(
                ClassItemId.of(OfficialClassIds.ARCHER, "bow"))
                .item().enchantments().get("minecraft:punch"));
        assertEquals("minecraft:healing", archer.loadout().require(
                ClassItemId.of(OfficialClassIds.ARCHER, "healing_potion"))
                .item().potion().orElseThrow().potionTypeKey());
        assertEquals(new InventoryPosition(5), archer.loadout().require(
                ArcherClass.INFINITY_ARROW).defaultPosition());
    }

    @Test
    void shotSelectionCyclesRainThenPoisonThenStandard() {
        assertEquals(ArcherShotMode.RAIN_OF_ARROWS, ArcherShotMode.NONE.next());
        assertEquals(ArcherShotMode.POISON_SHOT, ArcherShotMode.RAIN_OF_ARROWS.next());
        assertEquals(ArcherShotMode.NONE, ArcherShotMode.POISON_SHOT.next());
    }
}
