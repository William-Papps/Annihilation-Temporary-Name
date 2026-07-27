package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.boss.BossType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/** Single authoritative catalogue, shop layout, and active drop-pool registry. */
public final class SpecialItemRegistry {
    private final Map<SpecialItemId, SpecialItemDefinition> definitions;
    private final Map<BossType, List<SpecialItemId>> pools;

    public SpecialItemRegistry() {
        EnumMap<SpecialItemId, SpecialItemDefinition> values =
                new EnumMap<>(SpecialItemId.class);
        shop(values, SpecialItemId.HELMET_OF_EXTINGUISHMENT, "Helmet of Extinguishment", 10);
        shop(values, SpecialItemId.CHESTPLATE_OF_FORTITUDE, "Chestplate of Fortitude", 19);
        shop(values, SpecialItemId.LEGGINGS_OF_SWIFTNESS, "Leggings of Swiftness", 28);
        shop(values, SpecialItemId.BOOTS_OF_GRACE, "Boots of Grace", 37);
        shop(values, SpecialItemId.PICK_OF_SPEED, "Pick of Speed", 12);
        shop(values, SpecialItemId.PICK_OF_FORTUNE, "Pick of Fortune", 13);
        shop(values, SpecialItemId.BOW_OF_POWER, "Bow of Power", 21);
        shop(values, SpecialItemId.BOW_OF_AETHER, "Bow of Aether", 22);
        shop(values, SpecialItemId.SWORD_OF_VENOM, "Sword of Venom", 30);
        shop(values, SpecialItemId.SWORD_OF_FLAMES, "Sword of Flames", 31);
        shop(values, SpecialItemId.SWORD_OF_LOOTING, "Sword of Looting", 39);
        shop(values, SpecialItemId.SPLASH_POTION_OF_STRENGTH,
                "Splash Potion of Strength", 15);
        shop(values, SpecialItemId.SPLASH_POTION_OF_INVISIBILITY,
                "Splash Potion of Invisibility", 16);
        shop(values, SpecialItemId.SPLASH_POTION_OF_REGENERATION,
                "Splash Potion of Regeneration", 24);
        shop(values, SpecialItemId.POTION_OF_HASTE, "Potion of Haste", 25);
        shop(values, SpecialItemId.SPLASH_POTION_OF_POISON,
                "Splash Potion of Poison", 42);

        legendary(values, SpecialItemId.ANCESTRAL_KEYSTONE, "Ancestral Keystone",
                SpecialItemSource.TARUS, 10, List.of("Right-click: portable half-cost anvil"),
                "None", "None");
        legendary(values, SpecialItemId.BULLS_HOOVES, "Bull's Hooves",
                SpecialItemSource.TARUS, 11, List.of("Sneak 3s: Speed V for 10s"),
                "20 seconds", "Normal");
        legendary(values, SpecialItemId.CROWN_OF_THE_WITHERED, "Crown of the Withered",
                SpecialItemSource.THE_WITHER, 12,
                List.of("Wither immunity", "Resistance I below half health"), "None", "Normal");
        legendary(values, SpecialItemId.DETONATORS_MARK, "Detonator's Mark",
                SpecialItemSource.EASTER_BUNNY, 13,
                List.of("Mark up to 8 enemies", "Left-click detonates paired marks"),
                "10 second mark lifetime", "Normal");
        legendary(values, SpecialItemId.DOOMCARVER, "Doomcarver",
                SpecialItemSource.THE_WITHER, 14,
                List.of("10%: apply every negative effect for 5s"), "None", "Normal");
        legendary(values, SpecialItemId.EARTH_SHAKER, "Earth Shaker",
                SpecialItemSource.CELARIEL, 15,
                List.of("Right-click block: damaging slowing shockwave"), "20 seconds", "25");
        legendary(values, SpecialItemId.FIRWENS_FURY, "Firwen's Fury",
                SpecialItemSource.FIRWEN, 16,
                List.of("Full draw: three-arrow lightning volley"), "5 seconds", "6");
        legendary(values, SpecialItemId.FORGE_WALKERS_LEGGINGS, "Forge Walker's Leggings",
                SpecialItemSource.FIRWEN, 19,
                List.of("Permanent Haste I and Fire Resistance I"), "None", "Normal");
        legendary(values, SpecialItemId.GLUTTONS_EDGE, "Glutton's Edge",
                SpecialItemSource.FIRWEN, 20,
                List.of("15%: steal two food and saturation"), "None", "Normal");
        legendary(values, SpecialItemId.HORN_OF_THE_NORTH, "Horn of the North",
                SpecialItemSource.TARUS, 21,
                List.of("Ponder: nearby allies gain Speed and Resistance"), "60 seconds", "Normal");
        legendary(values, SpecialItemId.MOLTENBREAKER, "Moltenbreaker",
                SpecialItemSource.FIRWEN, 22, List.of("Automatically smelts normal block drops"),
                "None", "Normal");
        legendary(values, SpecialItemId.PERMAFROST_CORE, "Permafrost Core",
                SpecialItemSource.CELARIEL, 23,
                List.of("50% knockback", "15% to slow and freeze attacker"), "None", "Normal");
        legendary(values, SpecialItemId.PHANTOM_BLADE, "Phantom Blade",
                SpecialItemSource.TARUS, 24, List.of("Right-click: safe eight-block dash"),
                "10 seconds", "25");
        legendary(values, SpecialItemId.REAPERS_SCYTHE, "Reaper's Scythe",
                SpecialItemSource.THE_WITHER, 25,
                List.of("Right-click: five-block true-damage fang line"), "8 seconds", "Normal");
        legendary(values, SpecialItemId.SAVAGE_RATION, "Savage Ration",
                SpecialItemSource.TARUS, 28,
                List.of("Infinite fast food: +4 food and +12.8 saturation"), "None", "None");
        legendary(values, SpecialItemId.SNOWPIERCER, "Snowpiercer",
                SpecialItemSource.CELARIEL, 29,
                List.of("Full-draw hit: Slowness II and Mining Fatigue I"), "None", "Normal");
        legendary(values, SpecialItemId.STOMPER, "Stomper",
                SpecialItemSource.TARUS, 30,
                List.of("Full draw: delayed four-block launch ring"), "15 seconds", "3");
        legendary(values, SpecialItemId.TUNDRA_STRIDERS, "Tundra Striders",
                SpecialItemSource.CELARIEL, 31,
                List.of("Speed I and a temporary slowing frost trail"), "None", "Normal");
        legendary(values, SpecialItemId.WINTERS_WRATH, "Winter's Wrath",
                SpecialItemSource.CELARIEL, 32,
                List.of("Sneak: damaging ten-second snowstorm"), "15-30 seconds", "15 per second");
        legendary(values, SpecialItemId.WITHER_SHOT, "Wither Shot",
                SpecialItemSource.THE_WITHER, 33,
                List.of("Full draw: guided Wither Skeleton projectile"), "None", "10");
        legendary(values, SpecialItemId.WITHERED_RETRIBUTION, "Withered Retribution",
                SpecialItemSource.THE_WITHER, 34,
                List.of("10%: reflect 0.5-2 hearts by missing health"), "None", "Normal");

        if (values.size() != SpecialItemId.values().length) {
            throw new IllegalStateException("Every special item must be registered exactly once");
        }
        definitions = Map.copyOf(values);
        EnumMap<BossType, List<SpecialItemId>> activePools = new EnumMap<>(BossType.class);
        activePools.put(BossType.THE_WITHER, List.of(
                SpecialItemId.CROWN_OF_THE_WITHERED, SpecialItemId.DOOMCARVER,
                SpecialItemId.REAPERS_SCYTHE, SpecialItemId.WITHER_SHOT,
                SpecialItemId.WITHERED_RETRIBUTION));
        activePools.put(BossType.CELARIEL, List.of(
                SpecialItemId.EARTH_SHAKER, SpecialItemId.PERMAFROST_CORE,
                SpecialItemId.SNOWPIERCER, SpecialItemId.TUNDRA_STRIDERS,
                SpecialItemId.WINTERS_WRATH));
        activePools.put(BossType.FIRWEN, List.of(
                SpecialItemId.FIRWENS_FURY, SpecialItemId.FORGE_WALKERS_LEGGINGS,
                SpecialItemId.GLUTTONS_EDGE, SpecialItemId.MOLTENBREAKER));
        pools = Map.copyOf(activePools);
    }

    public SpecialItemDefinition require(SpecialItemId id) {
        SpecialItemDefinition definition = definitions.get(id);
        if (definition == null) {
            throw new IllegalArgumentException("Unregistered item " + id);
        }
        return definition;
    }

    public Optional<SpecialItemDefinition> find(String id) {
        return SpecialItemId.parse(id).map(definitions::get);
    }

    public List<SpecialItemDefinition> shopItems() {
        return definitions.values().stream()
                .filter(value -> value.category() == SpecialItemCategory.BOSS_SHOP_REWARD)
                .sorted((a, b) -> Integer.compare(
                        a.shopSlot().orElseThrow(), b.shopSlot().orElseThrow()))
                .toList();
    }

    public List<SpecialItemDefinition> catalogue() {
        return definitions.values().stream()
                .filter(value -> value.category() == SpecialItemCategory.LEGENDARY)
                .sorted((a, b) -> Integer.compare(
                        a.catalogueSlot().orElseThrow(), b.catalogueSlot().orElseThrow()))
                .toList();
    }

    public List<SpecialItemId> pool(BossType type) {
        return pools.getOrDefault(type, List.of());
    }

    public Map<BossType, List<SpecialItemId>> pools() {
        return pools;
    }

    private static void shop(
            Map<SpecialItemId, SpecialItemDefinition> values,
            SpecialItemId id,
            String name,
            int slot
    ) {
        values.put(id, new SpecialItemDefinition(id, name,
                SpecialItemCategory.BOSS_SHOP_REWARD, SpecialItemSource.BOSS_SHOP,
                OptionalInt.of(slot), OptionalInt.empty(), shopLore(id),
                "", ""));
    }

    private static List<String> shopLore(SpecialItemId id) {
        return switch (id) {
            case HELMET_OF_EXTINGUISHMENT -> List.of(
                    "Extinguishment: immune to fire and burning",
                    "Full set: Invisibility I");
            case CHESTPLATE_OF_FORTITUDE -> List.of(
                    "Fortitude: enemy hits grant Regeneration I for 5s",
                    "Full set: Invisibility I");
            case LEGGINGS_OF_SWIFTNESS -> List.of(
                    "Swiftness: enemy hits grant Speed I for 5s",
                    "Full set: Invisibility I");
            case BOOTS_OF_GRACE -> List.of(
                    "Grace: prevents fall damage",
                    "Full set: Invisibility I");
            case BOW_OF_AETHER -> List.of(
                    "Aether: enemy arrows apply Levitation I for 5s",
                    "Cooldown: 5 seconds");
            case SWORD_OF_VENOM -> List.of(
                    "Venom: 10% chance to apply Poison II for 5s");
            default -> List.of();
        };
    }

    private static void legendary(
            Map<SpecialItemId, SpecialItemDefinition> values,
            SpecialItemId id,
            String name,
            SpecialItemSource source,
            int slot,
            List<String> lore,
            String cooldown,
            String durability
    ) {
        values.put(id, new SpecialItemDefinition(id, name,
                SpecialItemCategory.LEGENDARY, source,
                OptionalInt.empty(), OptionalInt.of(slot), lore,
                cooldown, durability));
    }
}
