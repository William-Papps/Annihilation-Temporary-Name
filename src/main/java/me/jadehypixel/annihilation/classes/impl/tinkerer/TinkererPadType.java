package me.jadehypixel.annihilation.classes.impl.tinkerer;

import org.bukkit.Material;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Arrays;
import java.util.Optional;

enum TinkererPadType {
    REDSTONE(Material.REDSTONE_BLOCK, Material.REDSTONE, PotionEffectType.SPEED, 0),
    COAL(Material.COAL_BLOCK, Material.COAL, PotionEffectType.HASTE, 0),
    DIAMOND(Material.DIAMOND_BLOCK, Material.DIAMOND, PotionEffectType.SPEED, 1),
    GOLD(Material.GOLD_BLOCK, Material.GOLD_INGOT, PotionEffectType.HASTE, 1),
    EMERALD(Material.EMERALD_BLOCK, Material.EMERALD, PotionEffectType.ABSORPTION, 0);

    private final Material baseMaterial;
    private final Material fragmentMaterial;
    private final PotionEffectType effectType;
    private final int amplifier;

    TinkererPadType(
            Material baseMaterial,
            Material fragmentMaterial,
            PotionEffectType effectType,
            int amplifier
    ) {
        this.baseMaterial = baseMaterial;
        this.fragmentMaterial = fragmentMaterial;
        this.effectType = effectType;
        this.amplifier = amplifier;
    }

    Material baseMaterial() {
        return baseMaterial;
    }

    Material fragmentMaterial() {
        return fragmentMaterial;
    }

    PotionEffectType effectType() {
        return effectType;
    }

    int amplifier() {
        return amplifier;
    }

    int durationSeconds(TinkererSettings settings) {
        return switch (this) {
            case REDSTONE -> settings.speedOneSeconds();
            case COAL -> settings.hasteOneSeconds();
            case DIAMOND -> settings.speedTwoSeconds();
            case GOLD -> settings.hasteTwoSeconds();
            case EMERALD -> settings.absorptionSeconds();
        };
    }

    int durationTicks(TinkererSettings settings) {
        return Math.multiplyExact(durationSeconds(settings), 20);
    }

    PotionEffect effect(TinkererSettings settings) {
        return new PotionEffect(effectType, durationTicks(settings), amplifier, true, true);
    }

    static Optional<TinkererPadType> fromBase(Material material) {
        return Arrays.stream(values())
                .filter(type -> type.baseMaterial == material)
                .findFirst();
    }
}
