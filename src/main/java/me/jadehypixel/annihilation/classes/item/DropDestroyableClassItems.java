package me.jadehypixel.annihilation.classes.item;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.bukkit.Material;

import java.util.EnumSet;
import java.util.Set;

/**
 * Explicit player-approved class items whose drop key destroys the item rather
 * than placing it into the world. They remain soulbound for every other rule.
 */
public final class DropDestroyableClassItems {
    private static final Set<ClassItemId> ITEMS = Set.of(
            item(OfficialClassIds.ACROBAT, "bow"), item(OfficialClassIds.ACROBAT, "arrows"),
            item(OfficialClassIds.ALCHEMIST, "tome"), item(OfficialClassIds.ALCHEMIST, "brewing_stand"),
            item(OfficialClassIds.ARCHER, "bow"), item(OfficialClassIds.ARCHER, "infinity_arrow"),
            item(OfficialClassIds.ARCHER, "healing_potion"), item(OfficialClassIds.BERSERKER, "sword"),
            item(OfficialClassIds.BLOODMAGE, "sword"), item(OfficialClassIds.ENGINEER, "sword"),
            item(OfficialClassIds.ENGINEER, "evertool"), item(OfficialClassIds.FARMER, "hoe"),
            item(OfficialClassIds.FARMER, "chest"), item(OfficialClassIds.HANDYMAN, "pickaxe"),
            item(OfficialClassIds.LUMBERJACK, "axe"), item(OfficialClassIds.MERCENARY, "helmet"),
            item(OfficialClassIds.MINER, "pickaxe"), item(OfficialClassIds.NEPTUNE, "sword"),
            item(OfficialClassIds.NINJA, "sword"), item(OfficialClassIds.PYRO, "sword"),
            item(OfficialClassIds.PYRO, "healing_potion"), item(OfficialClassIds.SCORPIO, "sword"),
            item(OfficialClassIds.SCOUT, "sword"), item(OfficialClassIds.SNIPER, "compound_bow"),
            item(OfficialClassIds.SNIPER, "arrows"), item(OfficialClassIds.SPY, "golden_sword"),
            item(OfficialClassIds.TANK, "sword"), item(OfficialClassIds.TINKERER, "sword"),
            item(OfficialClassIds.TINKERER, "speed_pad"), item(OfficialClassIds.TINKERER, "haste_pad"),
            item(OfficialClassIds.VAMPIRE, "sword"), item(OfficialClassIds.WARRIOR, "healing_potion"));
    private static final Set<Material> COMMON_STARTER_ITEMS = EnumSet.of(
            Material.WOODEN_SWORD, Material.WOODEN_PICKAXE,
            Material.WOODEN_AXE, Material.WOODEN_SHOVEL,
            Material.LEATHER_HELMET, Material.LEATHER_CHESTPLATE,
            Material.LEATHER_LEGGINGS, Material.LEATHER_BOOTS);

    private DropDestroyableClassItems() {
    }

    public static boolean contains(ClassItemId itemId) {
        return ITEMS.contains(itemId);
    }

    public static boolean contains(ClassItemId itemId, Material material) {
        return contains(itemId) || COMMON_STARTER_ITEMS.contains(material);
    }

    private static ClassItemId item(
            me.jadehypixel.annihilation.classes.ClassId classId,
            String itemId
    ) {
        return ClassItemId.of(classId, itemId);
    }
}
