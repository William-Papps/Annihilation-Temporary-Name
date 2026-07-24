package me.jadehypixel.annihilation.classes.legacy;

import me.jadehypixel.annihilation.classes.AnnihilationClass;
import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.ClassMetadata;
import me.jadehypixel.annihilation.classes.ClassRegistry;
import me.jadehypixel.annihilation.classes.ClassSource;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.unlock.DefaultUnlock;
import me.jadehypixel.annihilation.classes.unlock.RankOrPurchase;
import me.jadehypixel.annihilation.classes.unlock.RankUnlock;
import me.jadehypixel.annihilation.classes.unlock.UnlockRequirement;
import me.jadehypixel.annihilation.classes.unlock.XpPurchase;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registers the six original plugin classes, replacing migrated implementations and appending
 * newly implemented classes in caller order.
 */
public final class LegacyClassCatalog {
    private static final int STANDARD_XP_COST = 15_000;

    private LegacyClassCatalog() {
    }

    public static ClassRegistry createRegistry() {
        return createRegistry(new AnnihilationClass[0]);
    }

    public static ClassRegistry createRegistry(AnnihilationClass... migratedClasses) {
        Map<ClassId, AnnihilationClass> replacements = new LinkedHashMap<>();
        for (AnnihilationClass migratedClass : migratedClasses) {
            AnnihilationClass previous = replacements.put(
                    migratedClass.metadata().id(), migratedClass);
            if (previous != null) {
                throw new IllegalArgumentException(
                        "Duplicate migrated class: " + migratedClass.metadata().id());
            }
        }

        ClassRegistry registry = new ClassRegistry();
        for (AnnihilationClass legacyClass : legacyClasses()) {
            registry.register(replacements.getOrDefault(legacyClass.metadata().id(), legacyClass));
            replacements.remove(legacyClass.metadata().id());
        }
        registry.registerAll(replacements.values());
        registry.freeze();
        return registry;
    }

    private static List<AnnihilationClass> legacyClasses() {
        return List.of(new LegacyClassAdapter(metadata(
                OfficialClassIds.CIVILIAN,
                "Civilian",
                "minecraft:crafting_table",
                "Adapt and craft with a versatile stone loadout.",
                List.of("A Wooden Sword, stone utility tools, a Chest, and the portable Craft O' Matic."),
                new DefaultUnlock(),
                "Civilian")), new LegacyClassAdapter(metadata(
                OfficialClassIds.WARRIOR,
                "Warrior",
                "minecraft:stone_sword",
                "Deal extra melee damage and enter a healing Frenzy.",
                List.of("Passive melee damage plus a timed Speed and healing Frenzy."),
                new RankUnlock(2_000),
                "Warrior")), new LegacyClassAdapter(metadata(
                OfficialClassIds.MINER,
                "Miner",
                "minecraft:gold_nugget",
                "Gather extra ore and trigger Gold Rush.",
                List.of("Doubles eligible resources and periodically earns Blast Furnaces."),
                new RankUnlock(250),
                "Miner")), new LegacyClassAdapter(metadata(
                OfficialClassIds.SCOUT,
                "Scout",
                "minecraft:fishing_rod",
                "Traverse the map with a combat-restricted Grapple.",
                List.of("Grapple to terrain and reduce fall damage while holding it."),
                new RankOrPurchase(50_000, STANDARD_XP_COST),
                "Scout")), new LegacyClassAdapter(metadata(
                OfficialClassIds.TRANSPORTER,
                "Transporter",
                "minecraft:quartz",
                "Link two team portals across the map.",
                List.of("Create a persistent portal pair that teammates can use."),
                new XpPurchase(STANDARD_XP_COST),
                "Transporter")), new LegacyClassAdapter(metadata(
                OfficialClassIds.TINKERER,
                "Tinkerer",
                "minecraft:redstone_block",
                "Build team buff pads and extract enchantments.",
                List.of("Place tiered pads and transfer enchantments into books."),
                new XpPurchase(STANDARD_XP_COST),
                "Tinkerer")));
    }

    private static ClassMetadata metadata(
            me.jadehypixel.annihilation.classes.ClassId id,
            String displayName,
            String iconKey,
            String shortDescription,
            List<String> description,
            UnlockRequirement unlockRequirement,
            String wikiPage
    ) {
        return new ClassMetadata(
                id,
                displayName,
                iconKey,
                shortDescription,
                description,
                unlockRequirement,
                List.of(ClassSource.of(
                        "Official Shotbow Wiki",
                        "https://wiki.shotbow.net/" + wikiPage))
        );
    }
}
