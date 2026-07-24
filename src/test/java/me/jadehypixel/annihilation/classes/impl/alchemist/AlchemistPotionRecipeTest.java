package me.jadehypixel.annihilation.classes.impl.alchemist;

import org.bukkit.Material;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlchemistPotionRecipeTest {
    @Test
    void acceptsOnlyDustedVersionsOfOfficialEnhancedPotions() {
        assertEquals(AlchemistPotionRecipe.SPEED,
                AlchemistPotionRecipe.fromDustedType(
                        PotionType.STRONG_SWIFTNESS).orElseThrow());
        assertEquals(AlchemistPotionRecipe.SPEED,
                AlchemistPotionRecipe.fromDustedType(
                        PotionType.LONG_SWIFTNESS).orElseThrow());
        assertEquals(AlchemistPotionRecipe.INVISIBILITY,
                AlchemistPotionRecipe.fromDustedType(
                        PotionType.LONG_INVISIBILITY).orElseThrow());
        assertTrue(AlchemistPotionRecipe.fromDustedType(PotionType.SWIFTNESS).isEmpty());
        assertTrue(AlchemistPotionRecipe.fromDustedType(PotionType.STRONG_POISON).isEmpty());
        assertTrue(AlchemistPotionRecipe.fromDustedType(PotionType.LONG_POISON).isEmpty());
    }

    @Test
    void carriesCurrentIngredientsAndSplashDowngradeLevels() {
        assertEquals(Material.BLAZE_POWDER, AlchemistPotionRecipe.STRENGTH.ingredient());
        assertEquals(Material.GHAST_TEAR, AlchemistPotionRecipe.REGENERATION.ingredient());
        assertEquals(Material.GOLDEN_CARROT, AlchemistPotionRecipe.INVISIBILITY.ingredient());
        assertEquals(Material.FERMENTED_SPIDER_EYE, AlchemistPotionRecipe.SLOWNESS.ingredient());
        assertEquals(Material.FERMENTED_SPIDER_EYE, AlchemistPotionRecipe.WEAKNESS.ingredient());
        assertEquals(PotionEffectType.SPEED, AlchemistPotionRecipe.SPEED.effectType());
        assertEquals(2, AlchemistPotionRecipe.SPEED.enhancedAmplifier());
        assertEquals(1, AlchemistPotionRecipe.SPEED.sharedSplashAmplifier());
        assertEquals(1, AlchemistPotionRecipe.REGENERATION.enhancedAmplifier());
        assertEquals(1, AlchemistPotionRecipe.REGENERATION.sharedSplashAmplifier());
    }

    @Test
    void scalesThrowerDurationLikeVanillaSplashDistance() {
        assertEquals(1_600, AlchemistEnhancedBrewing.scaledSplashDuration(1_600, 1.0D));
        assertEquals(800, AlchemistEnhancedBrewing.scaledSplashDuration(1_600, 0.5D));
        assertEquals(1, AlchemistEnhancedBrewing.scaledSplashDuration(1_600, 0.0D));
    }
}
