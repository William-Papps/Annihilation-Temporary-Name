package me.jadehypixel.annihilation.rank;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankServiceTest {
    private final RankService ranks = new RankService();

    @Test
    void resolvesEveryExactThresholdAndOneBelowTheNextThreshold() {
        for (int index = 0; index < RankDefinition.ordered().size(); index++) {
            RankDefinition rank = RankDefinition.ordered().get(index);
            assertEquals(rank, ranks.getRankForXp(rank.requiredRankXp()));
            if (index + 1 < RankDefinition.ordered().size()) {
                RankDefinition next = RankDefinition.ordered().get(index + 1);
                assertEquals(rank, ranks.getRankForXp(next.requiredRankXp() - 1L));
            }
        }
    }

    @Test
    void annihilatorRemainsMaximumAboveItsThreshold() {
        assertEquals(RankDefinition.ANNIHILATOR, ranks.getRankForXp(1_500_000L));
        assertEquals(RankDefinition.ANNIHILATOR, ranks.getRankForXp(Long.MAX_VALUE));
        assertTrue(ranks.getNextRank(RankDefinition.ANNIHILATOR).isEmpty());
    }

    @Test
    void progressUsesOnlyTheCurrentThresholdInterval() {
        RankProgress progress = ranks.progress(48_250L);

        assertEquals(RankDefinition.CHAMPION_II, progress.currentRank());
        assertEquals(RankDefinition.CHAMPION_III, progress.nextRank().orElseThrow());
        assertEquals(5_750L, progress.earnedInCurrentRank());
        assertEquals(17_500L, progress.requiredForNextRank());
        assertEquals(5_750.0D / 17_500.0D, progress.fraction(), 0.000_001D);
    }
}
