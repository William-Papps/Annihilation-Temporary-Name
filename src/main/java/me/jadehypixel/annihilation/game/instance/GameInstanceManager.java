package me.jadehypixel.annihilation.game.instance;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Registry, lookup indexes and exclusive player ownership for all games.
 */
public final class GameInstanceManager implements AutoCloseable {
    private final Map<UUID, GameInstance> byId = new LinkedHashMap<>();
    private final Map<String, UUID> byDisplayId = new LinkedHashMap<>();
    private final Map<String, UUID> byWorldId = new LinkedHashMap<>();
    private final Map<UUID, UUID> gameByPlayer = new LinkedHashMap<>();

    public synchronized GameInstance register(GameInstance game) {
        GameInstance checked = Objects.requireNonNull(game, "game");
        if (checked.lifecycle().terminal()) {
            throw new IllegalArgumentException("A terminal game cannot be registered");
        }
        if (byId.containsKey(checked.id())) {
            throw new IllegalArgumentException("Duplicate game UUID " + checked.id());
        }
        if (byDisplayId.containsKey(checked.displayId())) {
            throw new IllegalArgumentException(
                    "Duplicate game display ID " + checked.displayId());
        }
        List<String> ownedWorlds = ownedWorlds(checked);
        for (String worldId : ownedWorlds) {
            if (byWorldId.containsKey(worldId)) {
                throw new IllegalArgumentException(
                        "Mutable world '" + worldId
                                + "' is already owned by another game");
            }
        }
        byId.put(checked.id(), checked);
        byDisplayId.put(checked.displayId(), checked.id());
        ownedWorlds.forEach(worldId ->
                byWorldId.put(worldId, checked.id()));
        return checked;
    }

    public synchronized Optional<GameInstance> find(UUID gameId) {
        return Optional.ofNullable(byId.get(Objects.requireNonNull(gameId, "gameId")));
    }

    public synchronized Optional<GameInstance> findByDisplayId(String displayId) {
        UUID gameId = byDisplayId.get(Objects.requireNonNull(displayId, "displayId"));
        return gameId == null ? Optional.empty() : Optional.ofNullable(byId.get(gameId));
    }

    public synchronized Optional<GameInstance> findByWorld(String worldId) {
        UUID gameId = byWorldId.get(Objects.requireNonNull(worldId, "worldId"));
        return gameId == null ? Optional.empty() : Optional.ofNullable(byId.get(gameId));
    }

    public synchronized Optional<GameInstance> findByPlayer(UUID playerId) {
        UUID gameId = gameByPlayer.get(Objects.requireNonNull(playerId, "playerId"));
        return gameId == null ? Optional.empty() : Optional.ofNullable(byId.get(gameId));
    }

    public synchronized List<GameInstance> games() {
        return byId.values().stream()
                .sorted(Comparator.comparing(GameInstance::createdAt)
                        .thenComparing(GameInstance::displayId))
                .toList();
    }

    public synchronized List<GameInstance> games(GameCategory category) {
        return games().stream()
                .filter(game -> game.category() == Objects.requireNonNull(category, "category"))
                .toList();
    }

    public synchronized void assignParticipant(
            UUID gameId, UUID playerId, TeamId team) {
        GameInstance game = requireRegistered(gameId);
        claim(game, playerId);
        game.addParticipant(playerId);
        game.teams().assign(playerId, team);
        game.recordParticipantTeam(playerId, team);
        game.markUiChanged();
    }

    public synchronized void assignStagingParticipant(UUID gameId, UUID playerId) {
        GameInstance game = requireRegistered(gameId);
        claim(game, playerId);
        game.addParticipant(playerId);
        game.teams().remove(playerId);
        game.markUiChanged();
    }

    public synchronized void assignSpectator(UUID gameId, UUID playerId) {
        GameInstance game = requireRegistered(gameId);
        claim(game, playerId);
        game.addSpectator(playerId);
    }

    public synchronized void releasePlayer(UUID playerId) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        UUID gameId = gameByPlayer.remove(checkedPlayer);
        if (gameId == null) {
            return;
        }
        GameInstance game = byId.get(gameId);
        if (game != null) {
            game.removePlayer(checkedPlayer);
        }
    }

    public synchronized Optional<GameRewardPolicy> rewardPolicyForPlayer(UUID playerId) {
        return findByPlayer(playerId).map(GameInstance::rewardPolicy);
    }

    public synchronized Optional<GameInstance> remove(UUID gameId) {
        GameInstance game = byId.remove(Objects.requireNonNull(gameId, "gameId"));
        if (game == null) {
            return Optional.empty();
        }
        byDisplayId.remove(game.displayId());
        ownedWorlds(game).forEach(byWorldId::remove);
        List<UUID> ownedPlayers = new ArrayList<>();
        gameByPlayer.forEach((playerId, ownerId) -> {
            if (ownerId.equals(game.id())) {
                ownedPlayers.add(playerId);
            }
        });
        ownedPlayers.forEach(gameByPlayer::remove);
        game.close();
        return Optional.of(game);
    }

    public synchronized int size() {
        return byId.size();
    }

    @Override
    public synchronized void close() {
        RuntimeException failure = null;
        for (GameInstance game : new ArrayList<>(byId.values())) {
            try {
                game.close();
            } catch (RuntimeException error) {
                if (failure == null) {
                    failure = error;
                } else {
                    failure.addSuppressed(error);
                }
            }
        }
        byId.clear();
        byDisplayId.clear();
        byWorldId.clear();
        gameByPlayer.clear();
        if (failure != null) {
            throw failure;
        }
    }

    private GameInstance requireRegistered(UUID gameId) {
        GameInstance game = byId.get(Objects.requireNonNull(gameId, "gameId"));
        if (game == null) {
            throw new IllegalArgumentException("Unknown game UUID " + gameId);
        }
        return game;
    }

    private static List<String> ownedWorlds(GameInstance game) {
        List<String> result = new ArrayList<>();
        result.add(game.worldId());
        game.stagingWorldId().ifPresent(result::add);
        game.bossWorldId().ifPresent(result::add);
        return List.copyOf(result);
    }

    private void claim(GameInstance game, UUID playerId) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        UUID current = gameByPlayer.get(checkedPlayer);
        if (current != null && !current.equals(game.id())) {
            throw new IllegalStateException(
                    "Player " + checkedPlayer + " already belongs to game " + current);
        }
        gameByPlayer.put(checkedPlayer, game.id());
    }
}
