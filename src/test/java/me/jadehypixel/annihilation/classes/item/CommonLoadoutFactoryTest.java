package me.jadehypixel.annihilation.classes.item;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class CommonLoadoutFactoryTest {
    @Test
    void includesOnlyCommonToolsCompassAndArmorWithoutAGlobalShield() {
        ClassLoadout loadout = CommonLoadoutFactory.create(OfficialClassIds.CIVILIAN);
        Set<String> ids = loadout.entries().stream()
                .map(entry -> entry.item().id().itemId())
                .collect(Collectors.toSet());

        assertEquals(Set.of(
                "sword", "pickaxe", "axe", "shovel", "nexus_compass",
                "helmet", "chestplate", "leggings", "boots"), ids);
        assertFalse(ids.contains("food"));
        assertEquals("minecraft:wooden_sword", loadout.require(
                ClassItemId.of(OfficialClassIds.CIVILIAN, "sword")).item().materialKey());
        assertFalse(ids.contains("shield"));
    }

    @Test
    void savedPreferencesMoveOnlyInventoryItemsAndRepairCollisions() {
        ClassLoadout loadout = CommonLoadoutFactory.create(OfficialClassIds.CIVILIAN);
        LoadoutLayoutResolver resolver = new LoadoutLayoutResolver();

        Map<Integer, LoadoutEntry> resolved = resolver.resolve(loadout, Map.of(
                0, "nexus_compass",
                8, "sword",
                9, "missing_item",
                99, "pickaxe"
        ));

        assertEquals("nexus_compass", resolved.get(0).item().id().itemId());
        assertEquals("sword", resolved.get(8).item().id().itemId());
        assertFalse(resolved.values().stream()
                .anyMatch(entry -> entry.item().id().itemId().equals("shield")));
        assertEquals(5, resolved.size());
    }
}
