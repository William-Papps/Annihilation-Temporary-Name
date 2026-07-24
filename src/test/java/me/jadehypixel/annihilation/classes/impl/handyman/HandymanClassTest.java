package me.jadehypixel.annihilation.classes.impl.handyman;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.RankUnlock;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class HandymanClassTest {
    @Test
    void exposesOfficialIdentityRankSourcesAndEfficiencyPickaxe() {
        HandymanClass handyman = new HandymanClass();

        assertEquals(OfficialClassIds.HANDYMAN, handyman.metadata().id());
        assertEquals("minecraft:anvil", handyman.metadata().iconKey());
        assertEquals(40_000, assertInstanceOf(
                RankUnlock.class,
                handyman.metadata().unlockRequirement()).requiredPoints());
        assertEquals("https://wiki.shotbow.net/Handyman",
                handyman.metadata().sources().getFirst().uri().toString());

        var pickaxe = handyman.loadout().require(
                me.jadehypixel.annihilation.classes.item.ClassItemId.of(
                        OfficialClassIds.HANDYMAN, "pickaxe"));
        assertEquals("minecraft:wooden_pickaxe", pickaxe.item().materialKey());
        assertEquals(Map.of("minecraft:efficiency", 1), pickaxe.item().enchantments());
        assertEquals(new InventoryPosition(1), pickaxe.defaultPosition());
        assertEquals(9, handyman.loadout().entries().size());
    }
}
