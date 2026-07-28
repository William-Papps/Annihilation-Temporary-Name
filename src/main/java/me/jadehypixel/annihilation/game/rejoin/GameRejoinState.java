package me.jadehypixel.annihilation.game.rejoin;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Instance-owned, one-use reconnect sessions. */
public final class GameRejoinState {
    private final UUID gameId;
    private final Map<UUID, GameRejoinSession> sessions =
            new LinkedHashMap<>();

    public GameRejoinState(UUID gameId) {
        this.gameId = Objects.requireNonNull(gameId, "gameId");
    }

    public synchronized void save(GameRejoinSession session) {
        GameRejoinSession checked = Objects.requireNonNull(
                session, "session");
        if (!gameId.equals(checked.gameId())) {
            throw new IllegalArgumentException(
                    "Rejoin session belongs to another game");
        }
        sessions.put(checked.playerId(), checked);
    }

    public synchronized Optional<GameRejoinSession> find(UUID playerId) {
        return Optional.ofNullable(sessions.get(
                Objects.requireNonNull(playerId, "playerId")));
    }

    public synchronized Optional<GameRejoinSession> consume(UUID playerId) {
        return Optional.ofNullable(sessions.remove(
                Objects.requireNonNull(playerId, "playerId")));
    }

    public synchronized boolean remove(UUID playerId) {
        return sessions.remove(Objects.requireNonNull(
                playerId, "playerId")) != null;
    }

    public synchronized int size() {
        return sessions.size();
    }

    public synchronized Map<UUID, GameRejoinSession> snapshot() {
        return Map.copyOf(sessions);
    }

    public synchronized void clear() {
        sessions.clear();
    }
}
