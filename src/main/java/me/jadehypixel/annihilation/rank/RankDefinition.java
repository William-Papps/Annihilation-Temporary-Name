package me.jadehypixel.annihilation.rank;

import java.util.List;
import java.util.Locale;

/** Ordered lifetime Rank XP thresholds. Declaration order is progression order. */
public enum RankDefinition {
    NOVICE_I("Novice I", "Novice", 1, 0L),
    NOVICE_II("Novice II", "Novice", 2, 500L),
    NOVICE_III("Novice III", "Novice", 3, 1_250L),
    KNIGHT_I("Knight I", "Knight", 1, 2_500L),
    KNIGHT_II("Knight II", "Knight", 2, 4_500L),
    KNIGHT_III("Knight III", "Knight", 3, 7_000L),
    ELITE_I("Elite I", "Elite", 1, 10_500L),
    ELITE_II("Elite II", "Elite", 2, 15_000L),
    ELITE_III("Elite III", "Elite", 3, 21_000L),
    CHAMPION_I("Champion I", "Champion", 1, 30_000L),
    CHAMPION_II("Champion II", "Champion", 2, 42_500L),
    CHAMPION_III("Champion III", "Champion", 3, 60_000L),
    MASTER_I("Master I", "Master", 1, 85_000L),
    MASTER_II("Master II", "Master", 2, 120_000L),
    MASTER_III("Master III", "Master", 3, 170_000L),
    GRANDMASTER_I("Grandmaster I", "Grandmaster", 1, 240_000L),
    GRANDMASTER_II("Grandmaster II", "Grandmaster", 2, 340_000L),
    GRANDMASTER_III("Grandmaster III", "Grandmaster", 3, 480_000L),
    ASCENDANT_I("Ascendant I", "Ascendant", 1, 680_000L),
    ASCENDANT_II("Ascendant II", "Ascendant", 2, 950_000L),
    ASCENDANT_III("Ascendant III", "Ascendant", 3, 1_300_000L),
    ANNIHILATOR("Annihilator", "Annihilator", 0, 1_500_000L);

    private static final List<RankDefinition> ORDERED = List.of(values());

    private final String displayName;
    private final String family;
    private final int tier;
    private final long requiredRankXp;

    RankDefinition(String displayName, String family, int tier, long requiredRankXp) {
        this.displayName = displayName;
        this.family = family;
        this.tier = tier;
        this.requiredRankXp = requiredRankXp;
    }

    public String displayName() {
        return displayName;
    }

    public String family() {
        return family;
    }

    public int tier() {
        return tier;
    }

    public long requiredRankXp() {
        return requiredRankXp;
    }

    public boolean isMaximum() {
        return this == ANNIHILATOR;
    }

    public boolean isMainRankPromotion() {
        return (tier == 1 && ordinal() > NOVICE_I.ordinal()) || this == ANNIHILATOR;
    }

    public static List<RankDefinition> ordered() {
        return ORDERED;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
