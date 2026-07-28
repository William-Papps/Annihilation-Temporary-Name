package me.jadehypixel.annihilation.rank;

import java.util.Set;
import java.util.UUID;

public interface RankXpService {
    long getRankXp(UUID playerId);

    RankXpAwardResult setRankXp(UUID playerId, long amount, RankXpAwardReason reason);

    RankXpAwardResult addRankXp(UUID playerId, long amount, RankXpAwardReason reason);

    RankDefinition getRankForXp(long rankXp);

    java.util.Optional<RankDefinition> getNextRank(RankDefinition currentRank);

    /** Loads persisted state without firing gameplay events or scheduling another write. */
    void restoreRankXp(UUID playerId, long amount);

    Set<UUID> knownPlayerIds();
}
