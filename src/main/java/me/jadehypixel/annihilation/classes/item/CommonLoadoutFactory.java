package me.jadehypixel.annihilation.classes.item;

import me.jadehypixel.annihilation.classes.ClassId;

import java.util.ArrayList;
import java.util.List;

/**
 * Equipment documented as common to current Shotbow Annihilation classes.
 */
public final class CommonLoadoutFactory {
    private CommonLoadoutFactory() {
    }

    public static ClassLoadout create(ClassId classId) {
        List<LoadoutEntry> entries = new ArrayList<>();
        entries.add(inventory(classId, "sword", "minecraft:wooden_sword", "Wooden Sword", 0));
        entries.add(inventory(classId, "pickaxe", "minecraft:wooden_pickaxe", "Wooden Pickaxe", 1));
        entries.add(inventory(classId, "axe", "minecraft:wooden_axe", "Wooden Axe", 2));
        entries.add(inventory(classId, "shovel", "minecraft:wooden_shovel", "Wooden Shovel", 3));
        entries.add(new LoadoutEntry(
                ClassItemDefinition.simple(
                        ClassItemId.of(classId, "nexus_compass"),
                        "minecraft:compass",
                        1,
                        "Nexus Compass",
                        ClassItemPolicy.standardSoulbound()),
                new InventoryPosition(8)));
        entries.add(equipment(classId, "helmet", "minecraft:leather_helmet", "Leather Cap",
                EquipmentPosition.EquipmentSlot.HEAD));
        entries.add(equipment(classId, "chestplate", "minecraft:leather_chestplate", "Leather Tunic",
                EquipmentPosition.EquipmentSlot.CHEST));
        entries.add(equipment(classId, "leggings", "minecraft:leather_leggings", "Leather Pants",
                EquipmentPosition.EquipmentSlot.LEGS));
        entries.add(equipment(classId, "boots", "minecraft:leather_boots", "Leather Boots",
                EquipmentPosition.EquipmentSlot.FEET));
        return new ClassLoadout(classId, entries);
    }

    private static LoadoutEntry inventory(
            ClassId classId,
            String itemId,
            String material,
            String name,
            int slot
    ) {
        return new LoadoutEntry(
                ClassItemDefinition.simple(
                        ClassItemId.of(classId, itemId),
                        material,
                        1,
                        name,
                        ClassItemPolicy.passiveSoulbound()),
                new InventoryPosition(slot));
    }

    private static LoadoutEntry equipment(
            ClassId classId,
            String itemId,
            String material,
            String name,
            EquipmentPosition.EquipmentSlot slot
    ) {
        return new LoadoutEntry(
                ClassItemDefinition.simple(
                        ClassItemId.of(classId, itemId),
                        material,
                        1,
                        name,
                        ClassItemPolicy.passiveSoulbound()),
                new EquipmentPosition(slot));
    }
}
