package me.jadehypixel.annihilation.game.stats;

import java.util.Locale;

/** Immutable aggregate for exactly one player and statistics category. */
public record PlayerStatistics(
        long gamesPlayed,
        long wins,
        long losses,
        long kills,
        long bowKills,
        long totalKills,
        long deaths,
        long assists,
        long nexusDamage,
        long nexusHits,
        long nexusHeals,
        long nexusFinalBlows,
        long bossDamage,
        long bossKills,
        long rankXpEarned,
        long kitXpEarned,
        long timePlayedSeconds,
        long gamesHosted
) {
    public PlayerStatistics {
        if (gamesPlayed < 0L || wins < 0L || losses < 0L
                || kills < 0L || bowKills < 0L || totalKills < 0L
                || deaths < 0L || assists < 0L || nexusDamage < 0L
                || nexusHits < 0L || nexusHeals < 0L
                || nexusFinalBlows < 0L || bossDamage < 0L
                || bossKills < 0L || rankXpEarned < 0L
                || kitXpEarned < 0L || timePlayedSeconds < 0L
                || gamesHosted < 0L) {
            throw new IllegalArgumentException(
                    "Statistics cannot be negative");
        }
        if (Long.MAX_VALUE - kills < bowKills
                || totalKills < kills + bowKills) {
            throw new IllegalArgumentException(
                    "Total kills cannot be below melee plus bow kills");
        }
    }

    public static PlayerStatistics empty() {
        return new PlayerStatistics(
                0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L,
                0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L);
    }

    public String killDeathRatio() {
        if (deaths == 0L) {
            return Long.toString(totalKills);
        }
        return String.format(
                Locale.ROOT, "%.2f", totalKills / (double) deaths);
    }
}
