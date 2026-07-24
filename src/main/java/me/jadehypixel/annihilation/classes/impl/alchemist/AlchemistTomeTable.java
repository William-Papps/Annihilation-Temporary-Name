package me.jadehypixel.annihilation.classes.impl.alchemist;

import me.jadehypixel.annihilation.classes.random.ChanceRoller;
import org.bukkit.Material;

import java.util.List;
import java.util.Objects;

final class AlchemistTomeTable {
    private static final List<Material> VERY_COMMON = List.of(
            Material.NETHER_WART,
            Material.FERMENTED_SPIDER_EYE);
    private static final List<Material> COMMON = List.of(
            Material.GLISTERING_MELON_SLICE,
            Material.GOLDEN_CARROT,
            Material.SUGAR,
            Material.SPIDER_EYE,
            Material.MAGMA_CREAM);
    private static final List<Material> UNCOMMON = List.of(Material.GLOWSTONE_DUST);
    private static final List<Material> RARE = List.of(Material.GHAST_TEAR);
    private static final List<Material> EXTREMELY_RARE_BEFORE_PHASE_FOUR =
            List.of(Material.BLAZE_POWDER);
    private static final List<Material> EXTREMELY_RARE_PHASE_FOUR = List.of(
            Material.BLAZE_POWDER,
            Material.GUNPOWDER);
    private static final List<Material> JUNK = List.of(
            Material.ROTTEN_FLESH,
            Material.POISONOUS_POTATO,
            Material.SNOWBALL,
            Material.STRING);

    private AlchemistTomeTable() {
    }

    static Material roll(
            ChanceRoller random,
            AlchemistSettings.TomeWeights weights,
            boolean phaseFourOrLater
    ) {
        ChanceRoller checkedRandom = Objects.requireNonNull(random, "random");
        TomeTier tier = tierFor(checkedRandom.betweenInclusive(0, 99), weights);
        List<Material> choices = choices(tier, phaseFourOrLater);
        return choices.get(checkedRandom.betweenInclusive(0, choices.size() - 1));
    }

    static TomeTier tierFor(int percentile, AlchemistSettings.TomeWeights weights) {
        if (percentile < 0 || percentile > 99) {
            throw new IllegalArgumentException("percentile must be between 0 and 99");
        }
        AlchemistSettings.TomeWeights checked = Objects.requireNonNull(weights, "weights");
        int boundary = checked.veryCommon();
        if (percentile < boundary) {
            return TomeTier.VERY_COMMON;
        }
        boundary += checked.common();
        if (percentile < boundary) {
            return TomeTier.COMMON;
        }
        boundary += checked.uncommon();
        if (percentile < boundary) {
            return TomeTier.UNCOMMON;
        }
        boundary += checked.rare();
        if (percentile < boundary) {
            return TomeTier.RARE;
        }
        boundary += checked.extremelyRare();
        return percentile < boundary ? TomeTier.EXTREMELY_RARE : TomeTier.JUNK;
    }

    static List<Material> choices(TomeTier tier, boolean phaseFourOrLater) {
        return switch (Objects.requireNonNull(tier, "tier")) {
            case VERY_COMMON -> VERY_COMMON;
            case COMMON -> COMMON;
            case UNCOMMON -> UNCOMMON;
            case RARE -> RARE;
            case EXTREMELY_RARE -> phaseFourOrLater
                    ? EXTREMELY_RARE_PHASE_FOUR : EXTREMELY_RARE_BEFORE_PHASE_FOUR;
            case JUNK -> JUNK;
        };
    }

    enum TomeTier {
        VERY_COMMON,
        COMMON,
        UNCOMMON,
        RARE,
        EXTREMELY_RARE,
        JUNK
    }
}
