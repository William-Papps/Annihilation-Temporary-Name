package me.jadehypixel.annihilation.rank;

public record RankMatchSessionSnapshot(
        long rankXpEarned,
        int killsRewarded,
        int assistsRewarded,
        int defensiveKills,
        long nexusDamageHealthRewarded,
        long nexusXpRewarded,
        int activeMinutesRewarded,
        boolean matchCompletionProcessed,
        boolean capMessageSent
) {
}
