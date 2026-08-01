package me.jadehypixel.annihilation.classes.item;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.bukkit.Material;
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

    @Test
    void treatsOnlyTaggedCommonWoodToolsAndLeatherArmorAsDestroyable() {
        assertTrue(DropDestroyableClassItems.contains(
                ClassItemId.of(OfficialClassIds.CIVILIAN, "pickaxe"), Material.WOODEN_PICKAXE));
        assertTrue(DropDestroyableClassItems.contains(
                ClassItemId.of(OfficialClassIds.CIVILIAN, "helmet"), Material.LEATHER_HELMET));
        assertFalse(DropDestroyableClassItems.contains(
                ClassItemId.of(OfficialClassIds.CIVILIAN, "sword"), Material.STONE_SWORD));
        assertFalse(DropDestroyableClassItems.contains(
                ClassItemId.of(OfficialClassIds.SCOUT, "grapple"), Material.FISHING_ROD));
    }
}
