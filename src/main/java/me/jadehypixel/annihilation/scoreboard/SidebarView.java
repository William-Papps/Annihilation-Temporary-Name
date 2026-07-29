package me.jadehypixel.annihilation.scoreboard;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Immutable authoritative data rendered for one sidebar viewer. */
public record SidebarView(
        ScoreboardContext context,
        UUID gameId,
        boolean hosted,
        String mapName,
        int phase,
        boolean voting,
        List<GameSummary> currentGames,
        int hostedGameCount,
        List<NexusSummary> nexuses,
        BossScoreboardView boss
) {
    public SidebarView {
        context = Objects.requireNonNull(context, "context");
        mapName = mapName == null ? "" : mapName.trim();
        currentGames = List.copyOf(Objects.requireNonNull(
                currentGames, "currentGames"));
        nexuses = List.copyOf(Objects.requireNonNull(nexuses, "nexuses"));
        boss = Objects.requireNonNull(boss, "boss");
        if (phase < 0 || phase > 5 || hostedGameCount < 0) {
            throw new IllegalArgumentException("Invalid sidebar phase or Hosted count");
        }
    }

    public Optional<UUID> owningGameId() {
        return Optional.ofNullable(gameId);
    }

    public record GameSummary(String mapName, String stateText, UUID gameId) {
        public GameSummary {
            mapName = Objects.requireNonNull(mapName, "mapName").trim();
            stateText = Objects.requireNonNull(stateText, "stateText").trim();
            if (mapName.isEmpty() || stateText.isEmpty()) {
                throw new IllegalArgumentException("Game summary text cannot be blank");
            }
        }
    }

    public record NexusSummary(
            TeamId team,
            int startingHealth,
            int currentHealth
    ) {
        public NexusSummary {
            team = Objects.requireNonNull(team, "team");
            if (startingHealth <= 0 || currentHealth < 0) {
                throw new IllegalArgumentException("Invalid Nexus health");
            }
            currentHealth = Math.min(currentHealth, startingHealth);
        }

        public boolean destroyed() {
            return currentHealth == 0;
        }
    }
}
