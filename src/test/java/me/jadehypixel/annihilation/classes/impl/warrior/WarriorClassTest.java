package me.jadehypixel.annihilation.classes.impl.warrior;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.RankUnlock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class WarriorClassTest {
    @Test
    void exposesOfficialMetadataPotionAndFrenzyLoadout() {
        WarriorClass warrior = new WarriorClass();

        assertEquals(2_000, assertInstanceOf(
                RankUnlock.class, warrior.metadata().unlockRequirement()).requiredPoints());
        assertEquals(new InventoryPosition(4), warrior.loadout().require(
                WarriorClass.FRENZY).defaultPosition());
        assertEquals("minecraft:healing", warrior.loadout().require(
                ClassItemId.of(OfficialClassIds.WARRIOR, "healing_potion"))
                .item().potion().orElseThrow().potionTypeKey());
    }

    @Test
    void damageBonusIsFlatAndDoublesOnlyDuringFrenzy() {
        assertEquals(1.0D, WarriorDamageRules.bonusDamage(false));
        assertEquals(2.0D, WarriorDamageRules.bonusDamage(true));
    }
}
