package me.jadehypixel.annihilation.classes.impl.alchemist;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

enum AlchemistPotionRecipe {
    SPEED(
            "Speed",
            Material.SUGAR,
            PotionEffectType.SPEED,
            2,
            1,
            Set.of(PotionType.STRONG_SWIFTNESS, PotionType.LONG_SWIFTNESS)),
    STRENGTH(
            "Strength",
            Material.BLAZE_POWDER,
            PotionEffectType.STRENGTH,
            2,
            1,
            Set.of(PotionType.STRONG_STRENGTH, PotionType.LONG_STRENGTH)),
    REGENERATION(
            "Regeneration",
            Material.GHAST_TEAR,
            PotionEffectType.REGENERATION,
            1,
            1,
            Set.of(PotionType.STRONG_REGENERATION, PotionType.LONG_REGENERATION)),
    INVISIBILITY(
            "Invisibility",
            Material.GOLDEN_CARROT,
            PotionEffectType.INVISIBILITY,
            0,
            0,
            Set.of(PotionType.LONG_INVISIBILITY)),
    SLOWNESS(
            "Slowness",
            Material.FERMENTED_SPIDER_EYE,
            PotionEffectType.SLOWNESS,
            2,
            1,
            Set.of(PotionType.STRONG_SLOWNESS, PotionType.LONG_SLOWNESS)),
    WEAKNESS(
            "Weakness",
            Material.FERMENTED_SPIDER_EYE,
            PotionEffectType.WEAKNESS,
            2,
            1,
            Set.of(PotionType.LONG_WEAKNESS));

    private final String displayName;
    private final Material ingredient;
    private final PotionEffectType effectType;
    private final int enhancedAmplifier;
    private final int sharedSplashAmplifier;
    private final Set<PotionType> dustedInputs;
    private final ClassItemId itemId;

    AlchemistPotionRecipe(
            String displayName,
            Material ingredient,
            PotionEffectType effectType,
            int enhancedAmplifier,
            int sharedSplashAmplifier,
            Set<PotionType> dustedInputs
    ) {
        this.displayName = displayName;
        this.ingredient = ingredient;
        this.effectType = effectType;
        this.enhancedAmplifier = enhancedAmplifier;
        this.sharedSplashAmplifier = sharedSplashAmplifier;
        this.dustedInputs = Set.copyOf(dustedInputs);
        this.itemId = ClassItemId.of(
                OfficialClassIds.ALCHEMIST,
                "enhanced_" + name().toLowerCase(java.util.Locale.ROOT));
    }

    String displayName() {
        return displayName;
    }

    Material ingredient() {
        return ingredient;
    }

    PotionEffectType effectType() {
        return effectType;
    }

    int enhancedAmplifier() {
        return enhancedAmplifier;
    }

    int sharedSplashAmplifier() {
        return sharedSplashAmplifier;
    }

    ClassItemId itemId() {
        return itemId;
    }

    List<PotionType> dustedInputs() {
        return dustedInputs.stream().toList();
    }

    Duration duration(AlchemistSettings.PotionDurations durations) {
        return switch (this) {
            case SPEED -> durations.speed();
            case STRENGTH -> durations.strength();
            case REGENERATION -> durations.regeneration();
            case INVISIBILITY -> durations.invisibility();
            case SLOWNESS -> durations.slowness();
            case WEAKNESS -> durations.weakness();
        };
    }

    static Optional<AlchemistPotionRecipe> fromDustedPotion(ItemStack item) {
        if (item == null || item.getType() != Material.POTION
                || !(item.getItemMeta() instanceof PotionMeta meta)
                || meta.hasCustomEffects()) {
            return Optional.empty();
        }
        return fromDustedType(meta.getBasePotionType());
    }

    static Optional<AlchemistPotionRecipe> fromDustedType(PotionType type) {
        if (type == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(recipe -> recipe.dustedInputs.contains(type))
                .findFirst();
    }

    static Optional<AlchemistPotionRecipe> fromItemId(ClassItemId itemId) {
        if (itemId == null || !itemId.classId().equals(OfficialClassIds.ALCHEMIST)) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(recipe -> recipe.itemId.equals(itemId))
                .findFirst();
    }
}
