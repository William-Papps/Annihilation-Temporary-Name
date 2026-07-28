package me.jadehypixel.annihilation.rank;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Resolves ordered rank thresholds and progress without owning player storage. */
public final class RankService {
    private final List<RankDefinition> ranks;

    public RankService() {
        this(RankDefinition.ordered());
    }

    RankService(List<RankDefinition> ranks) {
        this.ranks = List.copyOf(Objects.requireNonNull(ranks, "ranks"));
        if (this.ranks.isEmpty() || this.ranks.getFirst().requiredRankXp() != 0L) {
            throw new IllegalArgumentException("Rank registry must begin at zero");
        }
        long previous = -1L;
        for (RankDefinition rank : this.ranks) {
            if (rank.requiredRankXp() <= previous) {
                throw new IllegalArgumentException("Rank thresholds must be strictly increasing");
            }
            previous = rank.requiredRankXp();
        }
    }

    public RankDefinition getRankForXp(long rankXp) {
        if (rankXp < 0L) {
            throw new IllegalArgumentException("rankXp cannot be negative");
        }
        RankDefinition current = ranks.getFirst();
        for (RankDefinition rank : ranks) {
            if (rankXp < rank.requiredRankXp()) {
                break;
            }
            current = rank;
        }
        return current;
    }

    public Optional<RankDefinition> getNextRank(RankDefinition currentRank) {
        int index = ranks.indexOf(Objects.requireNonNull(currentRank, "currentRank"));
        if (index < 0) {
            throw new IllegalArgumentException("Rank is not registered: " + currentRank);
        }
        return index + 1 < ranks.size()
                ? Optional.of(ranks.get(index + 1))
                : Optional.empty();
    }

    public RankProgress progress(long rankXp) {
        RankDefinition current = getRankForXp(rankXp);
        Optional<RankDefinition> next = getNextRank(current);
        if (next.isEmpty()) {
            return new RankProgress(current, Optional.empty(), rankXp, 0L, 0L, 1.0D);
        }
        long earned = rankXp - current.requiredRankXp();
        long required = next.orElseThrow().requiredRankXp() - current.requiredRankXp();
        return new RankProgress(
                current,
                next,
                rankXp,
                earned,
                required,
                Math.max(0.0D, Math.min(1.0D, earned / (double) required)));
    }
}
