package me.jadehypixel.annihilation.game.instance;

import java.util.Objects;

/**
 * Central persistent-reward policy. Callers resolve this from the owning game,
 * never from a world name or host field.
 */
public record GameRewardPolicy(
        boolean awardsRankXp,
        boolean awardsKitXp,
        boolean awardsProgression,
        boolean recordsPublicStats,
        boolean recordsHostedStats,
        GameStatisticsCategory statisticsCategory
) {
    private static final GameRewardPolicy PUBLIC = new GameRewardPolicy(
            true,
            true,
            true,
            true,
            false,
            GameStatisticsCategory.PUBLIC_GAME_STATS);
    private static final GameRewardPolicy HOSTED = new GameRewardPolicy(
            false,
            false,
            false,
            false,
            true,
            GameStatisticsCategory.HOSTED_GAME_STATS);

    public GameRewardPolicy {
        statisticsCategory = Objects.requireNonNull(
                statisticsCategory, "statisticsCategory");
        if (recordsPublicStats == recordsHostedStats) {
            throw new IllegalArgumentException(
                    "A reward policy must record exactly one statistics category");
        }
        if (recordsPublicStats
                != (statisticsCategory == GameStatisticsCategory.PUBLIC_GAME_STATS)) {
            throw new IllegalArgumentException(
                    "Statistics flags do not match the mandatory category");
        }
    }

    public static GameRewardPolicy forCategory(GameCategory category) {
        return switch (Objects.requireNonNull(category, "category")) {
            case PUBLIC -> PUBLIC;
            case HOSTED -> HOSTED;
        };
    }
}
