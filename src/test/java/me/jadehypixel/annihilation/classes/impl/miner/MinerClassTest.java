package me.jadehypixel.annihilation.classes.impl.miner;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.item.InventoryPosition;
import me.jadehypixel.annihilation.classes.unlock.RankUnlock;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinerClassTest {
    private final MinerClass miner = new MinerClass();

    @Test
    void metadataUsesTheOfficialIdentityIconRankAndSource() {
        assertEquals(OfficialClassIds.MINER, miner.metadata().id());
        assertEquals("minecraft:gold_nugget", miner.metadata().iconKey());
        RankUnlock unlock = assertInstanceOf(
                RankUnlock.class, miner.metadata().unlockRequirement());
        assertEquals(250, unlock.requiredPoints());
        assertEquals("https://wiki.shotbow.net/Miner",
                miner.metadata().sources().getFirst().uri().toString());
    }

    @Test
    void loadoutMatchesTheCurrentOfficialItemsAndCommonRules() {
        var pickaxe = miner.loadout().require(item("pickaxe"));
        assertEquals("minecraft:stone_pickaxe", pickaxe.item().materialKey());
        assertEquals("Miner's Passion", pickaxe.item().displayName());
        assertEquals(Map.of("minecraft:efficiency", 1, "minecraft:unbreaking", 1),
                pickaxe.item().enchantments());
        assertEquals(new InventoryPosition(1), pickaxe.defaultPosition());

        var goldRush = miner.loadout().require(MinerClass.GOLD_RUSH);
        assertEquals("minecraft:gold_nugget", goldRush.item().materialKey());
        assertEquals("Gold Rush", goldRush.item().displayName());
        assertEquals(new InventoryPosition(4), goldRush.defaultPosition());

        Set<String> ids = miner.loadout().entries().stream()
                .map(entry -> entry.item().id().itemId())
                .collect(Collectors.toSet());
        assertFalse(ids.contains("food"));
        assertEquals(10, ids.size());
        assertTrue(miner.loadout().entries().stream()
                .allMatch(entry -> entry.item().policy().soulbound()));
        assertEquals("pickaxe", miner.legacyItemIdAliases().get("miner_pickaxe"));
        assertEquals("gold_rush", miner.legacyItemIdAliases().get("miners_luck"));
    }

    private static ClassItemId item(String itemId) {
        return ClassItemId.of(OfficialClassIds.MINER, itemId);
    }
}
