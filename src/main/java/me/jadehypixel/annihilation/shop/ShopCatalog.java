package me.jadehypixel.annihilation.shop;

import me.jadehypixel.annihilation.game.GamePhase;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ShopCatalog {
    private static final String VANILLA = "vanilla";
    private final Map<ShopType, Map<Integer, ShopEntry>> entries;

    public ShopCatalog(List<ShopEntryDefinition> definitions) {
        Objects.requireNonNull(definitions, "definitions");
        EnumMap<ShopType, Map<Integer, ShopEntry>> indexed = new EnumMap<>(ShopType.class);
        for (ShopType type : ShopType.values()) {
            indexed.put(type, new LinkedHashMap<>());
        }
        for (ShopEntryDefinition definition : definitions) {
            ShopEntry entry = definition.entry();
            if (entry.slot() >= definition.type().inventorySize()) {
                throw new IllegalArgumentException(
                        entry.id() + " does not fit in " + definition.type().id());
            }
            ShopEntry duplicate = indexed.get(definition.type()).putIfAbsent(entry.slot(), entry);
            if (duplicate != null) {
                throw new IllegalArgumentException(
                        "Duplicate " + definition.type().id() + " slot " + entry.slot());
            }
        }
        EnumMap<ShopType, Map<Integer, ShopEntry>> frozen = new EnumMap<>(ShopType.class);
        indexed.forEach((type, values) -> frozen.put(type, Map.copyOf(values)));
        entries = Map.copyOf(frozen);
    }

    public List<ShopEntry> entries(ShopType type) {
        return List.copyOf(entries.get(Objects.requireNonNull(type, "type")).values());
    }

    public Optional<ShopEntry> entryAt(ShopType type, int slot) {
        return Optional.ofNullable(entries.get(Objects.requireNonNull(type, "type")).get(slot));
    }

    public static ShopCatalog official() {
        List<ShopEntryDefinition> entries = new ArrayList<>();

        add(entries, ShopType.WEAPONS, entry("iron-helmet", 10, Material.IRON_HELMET,
                1, Material.GOLD_INGOT, 3, null, "Iron Helmet", "Iron Helmets"));
        add(entries, ShopType.WEAPONS, entry("iron-chestplate", 19, Material.IRON_CHESTPLATE,
                1, Material.GOLD_INGOT, 5, null, "Iron Chestplate", "Iron Chestplates"));
        add(entries, ShopType.WEAPONS, entry("iron-leggings", 28, Material.IRON_LEGGINGS,
                1, Material.GOLD_INGOT, 5, null, "Iron Leggings", "Iron Leggings"));
        add(entries, ShopType.WEAPONS, entry("iron-boots", 37, Material.IRON_BOOTS,
                1, Material.GOLD_INGOT, 3, null, "Iron Boots", "Iron Boots"));
        add(entries, ShopType.WEAPONS, entry("iron-sword", 12, Material.IRON_SWORD,
                1, Material.GOLD_INGOT, 1, null, "Iron Sword", "Iron Swords"));
        add(entries, ShopType.WEAPONS, entry("netherite-sword", 21, Material.NETHERITE_SWORD,
                1, Material.DIAMOND, 10, GamePhase.PHASE_5, "Netherite Sword", "Netherite Swords"));
        add(entries, ShopType.WEAPONS, entry("bow", 30, Material.BOW,
                1, Material.GOLD_INGOT, 1, null, "Bow", "Bows"));
        add(entries, ShopType.WEAPONS, entry("arrows", 39, Material.ARROW,
                16, Material.GOLD_INGOT, 1, null, "Arrow", "Arrows"));
        add(entries, ShopType.WEAPONS, customEntry("steak", 14, Material.COOKED_BEEF,
                VANILLA, Material.COOKED_BEEF, 10, Material.GOLD_INGOT, 5,
                null, "Steak", "Steaks"));
        add(entries, ShopType.WEAPONS, entry("cake", 15, Material.CAKE,
                1, Material.GOLD_INGOT, 1, null, "Cake", "Cakes"));
        add(entries, ShopType.WEAPONS, entry("cobweb", 16, Material.COBWEB,
                1, Material.GOLD_INGOT, 1, null, "Cobweb", "Cobwebs"));
        add(entries, ShopType.WEAPONS, entry("experience-bottles", 23, Material.EXPERIENCE_BOTTLE,
                3, Material.GOLD_INGOT, 2, null, "Bottle o' Enchanting", "Bottles o' Enchanting"));
        add(entries, ShopType.WEAPONS, entry("ender-pearl", 24, Material.ENDER_PEARL,
                1, Material.GOLD_INGOT, 35, null, "Ender Pearl", "Ender Pearls"));
        add(entries, ShopType.WEAPONS, entry("milk-bucket", 25, Material.MILK_BUCKET,
                1, Material.GOLD_INGOT, 5, null, "Milk Bucket", "Milk Buckets"));
        add(entries, ShopType.WEAPONS, customEntry("team-door", 41, Material.IRON_DOOR,
                "team-door", Material.IRON_DOOR, 1, Material.GOLD_INGOT, 10,
                null, "Team Door", "Team Doors"));
        add(entries, ShopType.WEAPONS, entry("sponge", 42, Material.SPONGE,
                1, Material.GOLD_INGOT, 5, null, "Sponge", "Sponges"));
        add(entries, ShopType.WEAPONS, customEntry("delaying-block", 43, Material.SEA_LANTERN,
                "delaying-block", Material.SEA_LANTERN, 1, Material.GOLD_INGOT, 20,
                null, "Delaying Block", "Delaying Blocks"));

        add(entries, ShopType.BREWING, entry("brewing-stand", 10, Material.BREWING_STAND,
                1, Material.GOLD_INGOT, 10, null, "Brewing Stand", "Brewing Stands"));
        add(entries, ShopType.BREWING, entry("glass-bottles", 19, Material.GLASS_BOTTLE,
                3, Material.GOLD_INGOT, 1, null, "Glass Bottle", "Glass Bottles"));
        add(entries, ShopType.BREWING, entry("nether-wart", 12, Material.NETHER_WART,
                1, Material.GOLD_INGOT, 5, null, "Nether Wart", "Nether Wart"));
        add(entries, ShopType.BREWING, entry("redstone", 13, Material.REDSTONE,
                1, Material.GOLD_INGOT, 3, null, "Redstone", "Redstone"));
        add(entries, ShopType.BREWING, entry("fermented-spider-eye", 14, Material.FERMENTED_SPIDER_EYE,
                1, Material.GOLD_INGOT, 3, null, "Fermented Spider Eye", "Fermented Spider Eyes"));
        add(entries, ShopType.BREWING, entry("magma-cream", 15, Material.MAGMA_CREAM,
                1, Material.GOLD_INGOT, 2, null, "Magma Cream", "Magma Cream"));
        add(entries, ShopType.BREWING, entry("sugar", 16, Material.SUGAR,
                1, Material.GOLD_INGOT, 2, null, "Sugar", "Sugar"));
        add(entries, ShopType.BREWING, entry("glistering-melon", 21, Material.GLISTERING_MELON_SLICE,
                1, Material.GOLD_INGOT, 2, null, "Glistering Melon Slice", "Glistering Melon Slices"));
        add(entries, ShopType.BREWING, entry("ghast-tear", 22, Material.GHAST_TEAR,
                1, Material.GOLD_INGOT, 15, null, "Ghast Tear", "Ghast Tears"));
        add(entries, ShopType.BREWING, entry("golden-carrot", 23, Material.GOLDEN_CARROT,
                1, Material.GOLD_INGOT, 2, null, "Golden Carrot", "Golden Carrots"));
        add(entries, ShopType.BREWING, entry("spider-eye", 24, Material.SPIDER_EYE,
                1, Material.GOLD_INGOT, 2, null, "Spider Eye", "Spider Eyes"));
        add(entries, ShopType.BREWING, entry("blaze-powder", 25, Material.BLAZE_POWDER,
                1, Material.GOLD_INGOT, 15, GamePhase.PHASE_4, "Blaze Powder", "Blaze Powder"));

        return new ShopCatalog(entries);
    }

    private static ShopEntry entry(
            String id,
            int slot,
            Material material,
            int rewardAmount,
            Material currency,
            int cost,
            GamePhase phase,
            String singular,
            String plural
    ) {
        return new ShopEntry(
                id, slot, material, VANILLA, material, rewardAmount, currency, cost,
                phase, singular, plural, false);
    }

    private static ShopEntry customEntry(
            String id,
            int slot,
            Material displayMaterial,
            String provider,
            Material rewardMaterial,
            int rewardAmount,
            Material currency,
            int cost,
            GamePhase phase,
            String singular,
            String plural
    ) {
        return new ShopEntry(
                id, slot, displayMaterial, provider, rewardMaterial, rewardAmount,
                currency, cost, phase, singular, plural, true);
    }

    private static void add(
            List<ShopEntryDefinition> entries,
            ShopType type,
            ShopEntry entry
    ) {
        entries.add(new ShopEntryDefinition(type, entry));
    }

    public record ShopEntryDefinition(ShopType type, ShopEntry entry) {
        public ShopEntryDefinition {
            type = Objects.requireNonNull(type, "type");
            entry = Objects.requireNonNull(entry, "entry");
        }
    }
}
