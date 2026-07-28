package me.jadehypixel.annihilation.rank;

import java.util.Objects;
import java.util.Optional;

public record RankProgress(
        RankDefinition currentRank,
        Optional<RankDefinition> nextRank,
        long totalRankXp,
        long earnedInCurrentRank,
        long requiredForNextRank,
        double fraction
) {
    public RankProgress {
        Objects.requireNonNull(currentRank, "currentRank");
        Objects.requireNonNull(nextRank, "nextRank");
        if (totalRankXp < 0L || earnedInCurrentRank < 0L || requiredForNextRank < 0L
                || !Double.isFinite(fraction) || fraction < 0.0D || fraction > 1.0D) {
            throw new IllegalArgumentException("Invalid rank progress");
        }
    }
}
