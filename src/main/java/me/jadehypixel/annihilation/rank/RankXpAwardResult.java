package me.jadehypixel.annihilation.rank;

import java.util.Objects;

public record RankXpAwardResult(
        long previousRankXp,
        long newRankXp,
        long requestedAmount,
        long amountActuallyAwarded,
        RankDefinition previousRank,
        RankDefinition newRank,
        boolean rankUp,
        boolean cappedByMatch,
        boolean cancelled
) {
    public RankXpAwardResult {
        if (previousRankXp < 0L || newRankXp < 0L) {
            throw new IllegalArgumentException("Rank XP cannot be negative");
        }
        Objects.requireNonNull(previousRank, "previousRank");
        Objects.requireNonNull(newRank, "newRank");
    }

    public RankXpAwardResult withMatchCap(long originalRequestedAmount) {
        return new RankXpAwardResult(
                previousRankXp,
                newRankXp,
                originalRequestedAmount,
                amountActuallyAwarded,
                previousRank,
                newRank,
                rankUp,
                originalRequestedAmount != requestedAmount,
                cancelled);
    }
}
