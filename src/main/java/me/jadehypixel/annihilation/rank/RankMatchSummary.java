package me.jadehypixel.annihilation.rank;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record RankMatchSummary(
        UUID playerId,
        long totalEarned,
        RankDefinition startingRank,
        RankDefinition endingRank,
        Map<RankXpAwardReason, Long> breakdown
) {
    public RankMatchSummary {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(startingRank, "startingRank");
        Objects.requireNonNull(endingRank, "endingRank");
        breakdown = Map.copyOf(Objects.requireNonNull(breakdown, "breakdown"));
    }
}
