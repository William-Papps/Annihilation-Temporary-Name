package me.jadehypixel.annihilation.scoreboard;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;

import java.util.Objects;

/** Typed presentation switches for the Annihilation sidebar. */
public record ScoreboardSettings(
        boolean enabled,
        boolean showCurrentGames,
        int maximumGameLines,
        boolean showVoting,
        boolean showHostedCount,
        boolean showMap,
        boolean showPhase,
        boolean showNexusHealth,
        int showBossFromPhase,
        boolean showLiveBossName,
        boolean showNextSpawnTimer,
        String timerFormat
) {
    public ScoreboardSettings {
        if (maximumGameLines < 1 || maximumGameLines > 12) {
            throw new IllegalArgumentException(
                    "scoreboard.main-lobby.maximum-game-lines must be between 1 and 12");
        }
        if (showBossFromPhase < 1 || showBossFromPhase > 5) {
            throw new IllegalArgumentException(
                    "scoreboard.game.show-boss-from-phase must be between 1 and 5");
        }
        timerFormat = Objects.requireNonNull(timerFormat, "timerFormat").trim();
        if (!"MM:SS".equals(timerFormat)) {
            throw new IllegalArgumentException(
                    "scoreboard.boss.timer-format currently supports only MM:SS");
        }
    }

    public static ScoreboardSettings from(ConfigurationSnapshot snapshot) {
        ConfigurationDocument config = Objects.requireNonNull(
                snapshot, "snapshot").require("config.yml");
        return new ScoreboardSettings(
                config.bool("scoreboard.enabled"),
                config.bool("scoreboard.main-lobby.show-current-games"),
                config.integer("scoreboard.main-lobby.maximum-game-lines"),
                config.bool("scoreboard.main-lobby.show-voting"),
                config.bool("scoreboard.main-lobby.show-hosted-count"),
                config.bool("scoreboard.game.show-map"),
                config.bool("scoreboard.game.show-phase"),
                config.bool("scoreboard.game.show-nexus-health"),
                config.integer("scoreboard.game.show-boss-from-phase"),
                config.bool("scoreboard.boss.show-live-boss-name"),
                config.bool("scoreboard.boss.show-next-spawn-timer"),
                config.text("scoreboard.boss.timer-format"));
    }
}
