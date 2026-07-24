package me.jadehypixel.annihilation.classes.impl.healer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.RankUnlock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class HealerClassTest {
    @Test
    void exposesOfficialRankMetadataAndBloodBagLoadout() {
        HealerClass healer = new HealerClass();

        assertEquals(OfficialClassIds.HEALER, healer.metadata().id());
        assertEquals(10_000, assertInstanceOf(
                RankUnlock.class, healer.metadata().unlockRequirement()).requiredPoints());
        assertEquals("minecraft:popped_chorus_fruit", healer.metadata().iconKey());
        assertEquals(new InventoryPosition(4),
                healer.loadout().require(HealerClass.BLOOD_BAG).defaultPosition());
        assertEquals("minecraft:popped_chorus_fruit",
                healer.loadout().require(HealerClass.BLOOD_BAG).item().materialKey());
    }
}
