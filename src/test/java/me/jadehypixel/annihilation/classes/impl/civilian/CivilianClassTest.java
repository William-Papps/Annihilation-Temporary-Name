package me.jadehypixel.annihilation.classes.impl.civilian;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.EquipmentPosition;
import me.jadehypixel.annihilation.classes.unlock.DefaultUnlock;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CivilianClassTest {
    private final CivilianClass civilian = new CivilianClass();

    @Test
    void metadataUsesTheOfficialIdentityIconUnlockAndSource() {
        assertEquals(OfficialClassIds.CIVILIAN, civilian.metadata().id());
        assertEquals("minecraft:crafting_table", civilian.metadata().iconKey());
        assertInstanceOf(DefaultUnlock.class, civilian.metadata().unlockRequirement());
        assertEquals("https://wiki.shotbow.net/Civilian",
                civilian.metadata().sources().getFirst().uri().toString());
    }

    @Test
    void loadoutMatchesTheCurrentOfficialStarterImageAndCommonRules() {
        assertEquals("minecraft:wooden_sword", material("sword"));
        assertEquals("minecraft:stone_pickaxe", material("pickaxe"));
        assertEquals("minecraft:stone_axe", material("axe"));
        assertEquals("minecraft:stone_shovel", material("shovel"));
        assertEquals("minecraft:chest", material("chest"));
        assertEquals("minecraft:brick", material("craft_o_matic"));
        assertEquals("minecraft:compass", material("nexus_compass"));

        Set<String> ids = civilian.loadout().entries().stream()
                .map(entry -> entry.item().id().itemId())
                .collect(Collectors.toSet());
        assertFalse(ids.contains("food"));
        assertEquals(11, ids.size());
        assertFalse(ids.contains("shield"));
    }

    @Test
    void allStarterItemsAreSoulboundAndCivilianHasNoShield() {
        assertTrue(civilian.loadout().entries().stream()
                .allMatch(entry -> entry.item().policy().soulbound()));
        assertTrue(civilian.loadout().find(item("shield")).isEmpty());
    }

    private String material(String itemId) {
        return civilian.loadout().require(item(itemId)).item().materialKey();
    }

    private static ClassItemId item(String itemId) {
        return ClassItemId.of(OfficialClassIds.CIVILIAN, itemId);
    }
}
