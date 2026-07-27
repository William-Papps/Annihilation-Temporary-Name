package me.jadehypixel.annihilation.boss.item;

import java.util.Locale;
import java.util.Optional;

/** Stable, PDC-backed identities for every boss reward. */
public enum SpecialItemId {
    HELMET_OF_EXTINGUISHMENT,
    CHESTPLATE_OF_FORTITUDE,
    LEGGINGS_OF_SWIFTNESS,
    BOOTS_OF_GRACE,
    PICK_OF_SPEED,
    PICK_OF_FORTUNE,
    BOW_OF_POWER,
    BOW_OF_AETHER,
    SWORD_OF_VENOM,
    SWORD_OF_FLAMES,
    SWORD_OF_LOOTING,
    SPLASH_POTION_OF_STRENGTH,
    SPLASH_POTION_OF_INVISIBILITY,
    SPLASH_POTION_OF_REGENERATION,
    POTION_OF_HASTE,
    SPLASH_POTION_OF_POISON,
    ANCESTRAL_KEYSTONE,
    BULLS_HOOVES,
    CROWN_OF_THE_WITHERED,
    DETONATORS_MARK,
    DOOMCARVER,
    EARTH_SHAKER,
    FIRWENS_FURY,
    FORGE_WALKERS_LEGGINGS,
    GLUTTONS_EDGE,
    HORN_OF_THE_NORTH,
    MOLTENBREAKER,
    PERMAFROST_CORE,
    PHANTOM_BLADE,
    REAPERS_SCYTHE,
    SAVAGE_RATION,
    SNOWPIERCER,
    STOMPER,
    TUNDRA_STRIDERS,
    WINTERS_WRATH,
    WITHER_SHOT,
    WITHERED_RETRIBUTION;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<SpecialItemId> parse(String value) {
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(valueOf(value.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }
}
