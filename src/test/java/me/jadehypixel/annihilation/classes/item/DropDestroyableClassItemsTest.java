package me.jadehypixel.annihilation.classes.item;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DropDestroyableClassItemsTest {
    @Test
    void containsOnlyThePlayerApprovedDestroyOnDropItems() {
        assertTrue(DropDestroyableClassItems.contains(
                ClassItemId.of(OfficialClassIds.SCOUT, "sword")));
        assertTrue(DropDestroyableClassItems.contains(
                ClassItemId.of(OfficialClassIds.TINKERER, "speed_pad")));
        assertTrue(DropDestroyableClassItems.contains(
                ClassItemId.of(OfficialClassIds.ALCHEMIST, "brewing_stand")));
        assertFalse(DropDestroyableClassItems.contains(
                ClassItemId.of(OfficialClassIds.SCOUT, "grapple")));
        assertFalse(DropDestroyableClassItems.contains(
                ClassItemId.of(OfficialClassIds.TINKERER, "tinkerer_book")));
    }
}
