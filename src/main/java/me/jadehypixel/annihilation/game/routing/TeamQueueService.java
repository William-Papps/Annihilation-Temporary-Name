package me.jadehypixel.annihilation.game.routing;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** FIFO, scope-local team preference queues. */
public final class TeamQueueService {
    private final Map<UUID, ScopeQueue> scopes = new LinkedHashMap<>();

    public synchronized QueuePosition enqueue(
            UUID scopeId,
            UUID playerId,
            TeamId team
    ) {
        UUID checkedScope = Objects.requireNonNull(scopeId, "scopeId");
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        TeamId checkedTeam = Objects.requireNonNull(team, "team");
        remove(checkedPlayer);
        ScopeQueue scope = scopes.computeIfAbsent(
                checkedScope, ignored -> new ScopeQueue());
        ArrayDeque<UUID> queue = scope.byTeam.computeIfAbsent(
                checkedTeam, ignored -> new ArrayDeque<>());
        queue.addLast(checkedPlayer);
        scope.playerTeams.put(checkedPlayer, checkedTeam);
        return new QueuePosition(checkedScope, checkedTeam, queue.size());
    }

    public synchronized Optional<QueuePosition> position(UUID playerId) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        for (Map.Entry<UUID, ScopeQueue> scope : scopes.entrySet()) {
            TeamId team = scope.getValue().playerTeams.get(checkedPlayer);
            if (team == null) {
                continue;
            }
            int position = 1;
            for (UUID queued : scope.getValue().byTeam.get(team)) {
                if (queued.equals(checkedPlayer)) {
                    return Optional.of(new QueuePosition(
                            scope.getKey(), team, position));
                }
                position++;
            }
        }
        return Optional.empty();
    }

    public synchronized Optional<QueuedPlayer> peek(
            UUID scopeId,
            TeamId team
    ) {
        ScopeQueue scope = scopes.get(Objects.requireNonNull(
                scopeId, "scopeId"));
        if (scope == null) {
            return Optional.empty();
        }
        ArrayDeque<UUID> queue = scope.byTeam.get(
                Objects.requireNonNull(team, "team"));
        return queue == null || queue.isEmpty()
                ? Optional.empty()
                : Optional.of(new QueuedPlayer(
                scopeId, queue.peekFirst(), team));
    }

    public synchronized boolean admit(QueuedPlayer queued) {
        QueuedPlayer checked = Objects.requireNonNull(queued, "queued");
        ScopeQueue scope = scopes.get(checked.scopeId());
        if (scope == null) {
            return false;
        }
        ArrayDeque<UUID> queue = scope.byTeam.get(checked.team());
        if (queue == null
                || !checked.playerId().equals(queue.peekFirst())) {
            return false;
        }
        queue.removeFirst();
        scope.playerTeams.remove(checked.playerId());
        prune(checked.scopeId(), scope, checked.team(), queue);
        return true;
    }

    public synchronized boolean remove(UUID playerId) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        for (Map.Entry<UUID, ScopeQueue> entry
                : new ArrayList<>(scopes.entrySet())) {
            ScopeQueue scope = entry.getValue();
            TeamId team = scope.playerTeams.remove(checkedPlayer);
            if (team == null) {
                continue;
            }
            ArrayDeque<UUID> queue = scope.byTeam.get(team);
            queue.remove(checkedPlayer);
            prune(entry.getKey(), scope, team, queue);
            return true;
        }
        return false;
    }

    public synchronized List<QueuedPlayer> entries(UUID scopeId) {
        UUID checkedScope = Objects.requireNonNull(scopeId, "scopeId");
        ScopeQueue scope = scopes.get(checkedScope);
        if (scope == null) {
            return List.of();
        }
        List<QueuedPlayer> entries = new ArrayList<>();
        for (TeamId team : TeamId.values()) {
            ArrayDeque<UUID> queue = scope.byTeam.get(team);
            if (queue != null) {
                queue.forEach(player -> entries.add(
                        new QueuedPlayer(checkedScope, player, team)));
            }
        }
        return List.copyOf(entries);
    }

    public synchronized void moveScope(UUID from, UUID to) {
        UUID checkedFrom = Objects.requireNonNull(from, "from");
        UUID checkedTo = Objects.requireNonNull(to, "to");
        if (checkedFrom.equals(checkedTo)) {
            return;
        }
        List<QueuedPlayer> queued = entries(checkedFrom);
        clearScope(checkedFrom);
        queued.forEach(entry ->
                enqueue(checkedTo, entry.playerId(), entry.team()));
    }

    public synchronized void clearScope(UUID scopeId) {
        scopes.remove(Objects.requireNonNull(scopeId, "scopeId"));
    }

    public synchronized void clear() {
        scopes.clear();
    }

    private void prune(
            UUID scopeId,
            ScopeQueue scope,
            TeamId team,
            ArrayDeque<UUID> queue
    ) {
        if (queue.isEmpty()) {
            scope.byTeam.remove(team);
        }
        if (scope.playerTeams.isEmpty()) {
            scopes.remove(scopeId);
        }
    }

    public record QueuePosition(
            UUID scopeId,
            TeamId team,
            int position
    ) {
        public QueuePosition {
            Objects.requireNonNull(scopeId, "scopeId");
            Objects.requireNonNull(team, "team");
            if (position < 1) {
                throw new IllegalArgumentException(
                        "position must be positive");
            }
        }
    }

    public record QueuedPlayer(
            UUID scopeId,
            UUID playerId,
            TeamId team
    ) {
        public QueuedPlayer {
            Objects.requireNonNull(scopeId, "scopeId");
            Objects.requireNonNull(playerId, "playerId");
            Objects.requireNonNull(team, "team");
        }
    }

    private static final class ScopeQueue {
        private final EnumMap<TeamId, ArrayDeque<UUID>> byTeam =
                new EnumMap<>(TeamId.class);
        private final Map<UUID, TeamId> playerTeams =
                new LinkedHashMap<>();
    }
}
