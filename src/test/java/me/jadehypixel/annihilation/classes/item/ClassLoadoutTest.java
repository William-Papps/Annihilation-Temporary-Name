package me.jadehypixel.annihilation.classes.item;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassLoadoutTest {
    @Test
    void validatesOwnershipIdsAndDefaultPositions() {
        LoadoutEntry sword = entry(OfficialClassIds.CIVILIAN, "sword", "minecraft:stone_sword", 0);

        assertThrows(IllegalArgumentException.class, () -> new ClassLoadout(
                OfficialClassIds.MINER, List.of(sword)));
        assertThrows(IllegalArgumentException.class, () -> new ClassLoadout(
                OfficialClassIds.CIVILIAN,
                List.of(sword, entry(OfficialClassIds.CIVILIAN, "pickaxe", "minecraft:stone_pickaxe", 0))));
        assertThrows(IllegalArgumentException.class, () -> new ClassLoadout(
                OfficialClassIds.CIVILIAN,
                List.of(sword, entry(OfficialClassIds.CIVILIAN, "sword", "minecraft:wooden_sword", 1))));
    }

    @Test
    void overlayReplacesByStableItemIdWithoutMutatingBase() {
        ClassLoadout base = new ClassLoadout(OfficialClassIds.CIVILIAN, List.of(
                entry(OfficialClassIds.CIVILIAN, "sword", "minecraft:wooden_sword", 0),
                entry(OfficialClassIds.CIVILIAN, "pickaxe", "minecraft:wooden_pickaxe", 1)
        ));
        ClassLoadout overrides = new ClassLoadout(OfficialClassIds.CIVILIAN, List.of(
                entry(OfficialClassIds.CIVILIAN, "sword", "minecraft:stone_sword", 0)
        ));

        ClassLoadout merged = ClassLoadout.overlay(base, overrides);

        assertEquals("minecraft:wooden_sword", base.require(
                ClassItemId.of(OfficialClassIds.CIVILIAN, "sword")).item().materialKey());
        assertEquals("minecraft:stone_sword", merged.require(
                ClassItemId.of(OfficialClassIds.CIVILIAN, "sword")).item().materialKey());
        assertEquals(2, merged.entries().size());
    }

    @Test
    void policiesAndCollectionsAreImmutable() {
        ClassItemPolicy policy = ClassItemPolicy.standardSoulbound();
        assertTrue(policy.abilityStatusVisible());
        assertFalse(ClassItemPolicy.utilitySoulbound().abilityStatusVisible());
        assertFalse(ClassItemPolicy.passiveSoulbound().abilityStatusVisible());
        ClassItemDefinition item = ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.CIVILIAN, "craft_o_matic"),
                "minecraft:brick",
                1,
                "Craft O' Matic",
                policy
        );
        ClassLoadout loadout = new ClassLoadout(OfficialClassIds.CIVILIAN,
                List.of(new LoadoutEntry(item, new InventoryPosition(4))));

        assertEquals(List.of(ItemHand.MAIN_HAND).stream().collect(java.util.stream.Collectors.toSet()),
                policy.usableHands());
        assertThrows(UnsupportedOperationException.class, () -> loadout.entries().clear());
    }

    @Test
    void slotAndMaterialValidationRejectsInvalidDefinitions() {
        assertThrows(IllegalArgumentException.class, () -> new InventoryPosition(36));
        assertThrows(IllegalArgumentException.class, () -> ClassItemDefinition.simple(
                ClassItemId.of(OfficialClassIds.CIVILIAN, "bad"),
                "stone",
                1,
                "Bad",
                ClassItemPolicy.passiveSoulbound()));
    }

    private static LoadoutEntry entry(ClassId classId, String itemId, String material, int slot) {
        ClassItemDefinition item = ClassItemDefinition.simple(
                ClassItemId.of(classId, itemId),
                material,
                1,
                itemId,
                ClassItemPolicy.passiveSoulbound()
        );
        return new LoadoutEntry(item, new InventoryPosition(slot));
    }
}
