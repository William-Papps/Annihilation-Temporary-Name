package me.jadehypixel.annihilation.rank;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Validated Rank XP policy snapshot. A running match keeps the snapshot it started with. */
public record RankProgressionSettings(
        boolean enabled,
        long playerKill,
        long assist,
        long defensiveKillBonus,
        long nexusDamagePerHealth,
        long nexusDamageMatchCap,
        long enemyNexusDestroyedTeam,
        long enemyNexusFinalHit,
        long matchCompletion,
        long matchWin,
        long matchLoss,
        long activeMinute,
        long activeMinuteMatchCap,
        long maximumPerMatch,
        Duration minimumMatchPlaytime,
        Duration assistWindow,
        double minimumAssistDamageFraction,
        Duration respawnProtection,
        Duration repeatedKillWindow,
        List<Double> repeatedKillScales,
        Duration activeTimeout,
        double minimumMatchActiveFraction,
        double defensiveKillRadius,
        long suspiciousAwardThreshold,
        String rankUpSound,
        float rankUpSoundVolume,
        float rankUpSoundPitch,
        boolean rankUpTitle,
        boolean announceMasterMainRanks,
        boolean announceGrandmasterMainRanks,
        boolean announceAscendantMainRanks,
        boolean announceAnnihilator
) {
    public RankProgressionSettings {
        Objects.requireNonNull(minimumMatchPlaytime, "minimumMatchPlaytime");
        Objects.requireNonNull(assistWindow, "assistWindow");
        Objects.requireNonNull(respawnProtection, "respawnProtection");
        Objects.requireNonNull(repeatedKillWindow, "repeatedKillWindow");
        Objects.requireNonNull(activeTimeout, "activeTimeout");
        repeatedKillScales = List.copyOf(Objects.requireNonNull(
                repeatedKillScales, "repeatedKillScales"));
        rankUpSound = Objects.requireNonNull(rankUpSound, "rankUpSound").trim();
        net.kyori.adventure.key.Key.key(rankUpSound);
        long[] amounts = {
                playerKill, assist, defensiveKillBonus, nexusDamagePerHealth,
                nexusDamageMatchCap, enemyNexusDestroyedTeam, enemyNexusFinalHit,
                matchCompletion, matchWin, matchLoss, activeMinute,
                activeMinuteMatchCap, maximumPerMatch
        };
        for (long amount : amounts) {
            if (amount < 0L) {
                throw new IllegalArgumentException("Rank XP values cannot be negative");
            }
        }
        if (maximumPerMatch < 1L || suspiciousAwardThreshold < 1L
                || defensiveKillRadius <= 0.0D || !Double.isFinite(defensiveKillRadius)
                || minimumAssistDamageFraction < 0.0D || minimumAssistDamageFraction > 1.0D
                || minimumMatchActiveFraction < 0.0D || minimumMatchActiveFraction > 1.0D
                || repeatedKillScales.isEmpty()
                || !Float.isFinite(rankUpSoundVolume) || rankUpSoundVolume < 0.0F
                || !Float.isFinite(rankUpSoundPitch) || rankUpSoundPitch <= 0.0F) {
            throw new IllegalArgumentException("Invalid Rank XP limits or presentation");
        }
        for (double scale : repeatedKillScales) {
            if (!Double.isFinite(scale) || scale < 0.0D || scale > 1.0D) {
                throw new IllegalArgumentException("Repeated-kill scales must be from 0 to 1");
            }
        }
    }

    public static RankProgressionSettings from(ConfigurationSnapshot snapshot) {
        ConfigurationDocument progression = Objects.requireNonNull(snapshot, "snapshot")
                .require("progression.yml");
        ConfigurationDocument defender = snapshot.require("classes/defender.yml");
        String root = "rank-xp.";
        String rewards = root + "rewards.";
        String limits = root + "limits.";
        String presentation = root + "presentation.";
        List<Double> scales = new ArrayList<>();
        for (Object value : progression.list(limits + "repeated-kill-scales")) {
            if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
                throw new IllegalArgumentException(
                        "Repeated-kill scales must contain finite numbers");
            }
            scales.add(number.doubleValue());
        }
        return new RankProgressionSettings(
                progression.bool(root + "enabled"),
                progression.integer(rewards + "player-kill"),
                progression.integer(rewards + "assist"),
                progression.integer(rewards + "defensive-kill-bonus"),
                progression.integer(rewards + "nexus-damage-per-health"),
                progression.integer(rewards + "nexus-damage-match-cap"),
                progression.integer(rewards + "enemy-nexus-destroyed-team"),
                progression.integer(rewards + "enemy-nexus-final-hit"),
                progression.integer(rewards + "match-completion"),
                progression.integer(rewards + "match-win"),
                progression.integer(rewards + "match-loss"),
                progression.integer(rewards + "active-minute"),
                progression.integer(rewards + "active-minute-match-cap"),
                progression.integer(limits + "maximum-per-match"),
                seconds(progression, limits + "minimum-match-playtime-seconds"),
                seconds(progression, limits + "assist-window-seconds"),
                progression.decimal(limits + "minimum-assist-damage-percent") / 100.0D,
                seconds(progression, limits + "respawn-protection-seconds"),
                seconds(progression, limits + "repeated-kill-window-seconds"),
                scales,
                seconds(progression, limits + "active-timeout-seconds"),
                progression.decimal(limits + "minimum-match-active-percent") / 100.0D,
                defender.decimal("mechanics.passive.nexus-radius"),
                progression.integer(root + "logging.suspicious-award-threshold"),
                progression.text(presentation + "rank-up-sound"),
                (float) progression.decimal(presentation + "rank-up-sound-volume"),
                (float) progression.decimal(presentation + "rank-up-sound-pitch"),
                progression.bool(presentation + "rank-up-title"),
                progression.bool(presentation + "global-announcements.master"),
                progression.bool(presentation + "global-announcements.grandmaster"),
                progression.bool(presentation + "global-announcements.ascendant"),
                progression.bool(presentation + "global-announcements.annihilator"));
    }

    private static Duration seconds(ConfigurationDocument document, String path) {
        return Duration.ofSeconds(document.integer(path));
    }
}
