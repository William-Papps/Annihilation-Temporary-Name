package me.jadehypixel.annihilation.game.routing;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.team.TeamId;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Owns one-use Public late-join staging sessions without granting loadouts. */
public final class PublicGameJoinService {
    private final GameInstanceManager games;
    private final Map<UUID, Session> sessions = new LinkedHashMap<>();
    private final Map<UUID, Set<UUID>> admittedByGame = new LinkedHashMap<>();
    private PublicGameRoutingSettings settings;

    public PublicGameJoinService(
            GameInstanceManager games,
            PublicGameRoutingSettings settings
    ) {
        this.games = Objects.requireNonNull(games, "games");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public synchronized void replaceSettings(
            PublicGameRoutingSettings settings
    ) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public synchronized BeginResult begin(
            UUID playerId,
            GameInstance game,
            GamePhase phase,
            boolean privileged
    ) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        GameInstance checkedGame = Objects.requireNonNull(game, "game");
        GamePhase checkedPhase = Objects.requireNonNull(phase, "phase");
        if (checkedGame.category() != GameCategory.PUBLIC
                || checkedGame.lifecycle() != GameLifecycleState.RUNNING) {
            return BeginResult.GAME_UNAVAILABLE;
        }
        Session existing = sessions.get(checkedPlayer);
        if (existing != null) {
            return existing.gameId().equals(checkedGame.id())
                    ? BeginResult.ALREADY_STAGING
                    : BeginResult.ALREADY_IN_GAME;
        }
        if (admittedByGame.getOrDefault(
                checkedGame.id(), Set.of()).contains(checkedPlayer)) {
            return BeginResult.ALREADY_PARTICIPATED;
        }
        if (!settings.lateJoiningEnabled()) {
            return BeginResult.LATE_JOINING_DISABLED;
        }
        int latestPhase = privileged
                ? settings.privilegedLatestJoinPhase()
                : settings.ordinaryLatestJoinPhase();
        if (checkedPhase.number() > latestPhase) {
            return BeginResult.PHASE_LOCKED;
        }
        Optional<GameInstance> owner = games.findByPlayer(checkedPlayer);
        if (owner.isPresent()) {
            return BeginResult.ALREADY_IN_GAME;
        }
        if (checkedGame.participants().size()
                + checkedGame.spectators().size()
                >= settings.maximumParticipants()) {
            return BeginResult.GAME_FULL;
        }
        games.assignStagingParticipant(checkedGame.id(), checkedPlayer);
        sessions.put(checkedPlayer, new Session(
                checkedGame.id(), Optional.empty(), Optional.empty()));
        return BeginResult.STARTED;
    }

    /**
     * Starts staging for a player who selected a team before its queue closed.
     * The prior queue commitment is allowed to outlive the normal phase cutoff.
     */
    public synchronized BeginResult beginQueued(
            UUID playerId,
            GameInstance game
    ) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        GameInstance checkedGame = Objects.requireNonNull(game, "game");
        if (checkedGame.category() != GameCategory.PUBLIC
                || checkedGame.lifecycle() != GameLifecycleState.RUNNING) {
            return BeginResult.GAME_UNAVAILABLE;
        }
        Session existing = sessions.get(checkedPlayer);
        if (existing != null) {
            return existing.gameId().equals(checkedGame.id())
                    ? BeginResult.ALREADY_STAGING
                    : BeginResult.ALREADY_IN_GAME;
        }
        if (admittedByGame.getOrDefault(
                checkedGame.id(), Set.of()).contains(checkedPlayer)) {
            return BeginResult.ALREADY_PARTICIPATED;
        }
        Optional<GameInstance> owner = games.findByPlayer(checkedPlayer);
        if (owner.isPresent()) {
            return BeginResult.ALREADY_IN_GAME;
        }
        if (checkedGame.participants().size()
                + checkedGame.spectators().size()
                >= settings.maximumParticipants()) {
            return BeginResult.GAME_FULL;
        }
        games.assignStagingParticipant(checkedGame.id(), checkedPlayer);
        sessions.put(checkedPlayer, new Session(
                checkedGame.id(), Optional.empty(), Optional.empty()));
        return BeginResult.STARTED;
    }

    public synchronized boolean staging(UUID playerId) {
        return sessions.containsKey(Objects.requireNonNull(
                playerId, "playerId"));
    }

    public synchronized Optional<Session> session(UUID playerId) {
        return Optional.ofNullable(sessions.get(
                Objects.requireNonNull(playerId, "playerId")));
    }

    public synchronized Map<TeamId, Integer> stagedTeamSizes(UUID gameId) {
        EnumMap<TeamId, Integer> sizes = new EnumMap<>(TeamId.class);
        sessions.values().stream()
                .filter(session -> session.gameId().equals(
                        Objects.requireNonNull(gameId, "gameId")))
                .flatMap(session -> session.team().stream())
                .forEach(team -> sizes.merge(team, 1, Integer::sum));
        return Map.copyOf(sizes);
    }

    public synchronized SelectionResult selectTeam(
            UUID playerId,
            TeamId team
    ) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        Session session = sessions.get(checkedPlayer);
        if (session == null) {
            return SelectionResult.NO_SESSION;
        }
        GameInstance game = games.find(session.gameId()).orElse(null);
        if (game == null || game.lifecycle() != GameLifecycleState.RUNNING) {
            cancel(checkedPlayer);
            return SelectionResult.GAME_UNAVAILABLE;
        }
        sessions.put(checkedPlayer, new Session(
                session.gameId(),
                Optional.of(Objects.requireNonNull(team, "team")),
                session.classId()));
        return SelectionResult.SELECTED;
    }

    public synchronized SelectionResult selectClass(
            UUID playerId,
            ClassId classId
    ) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        Session session = sessions.get(checkedPlayer);
        if (session == null) {
            return SelectionResult.NO_SESSION;
        }
        GameInstance game = games.find(session.gameId()).orElse(null);
        if (game == null || game.lifecycle() != GameLifecycleState.RUNNING) {
            cancel(checkedPlayer);
            return SelectionResult.GAME_UNAVAILABLE;
        }
        sessions.put(checkedPlayer, new Session(
                session.gameId(),
                session.team(),
                Optional.of(Objects.requireNonNull(classId, "classId"))));
        return SelectionResult.SELECTED;
    }

    public synchronized Optional<CompletedJoin> complete(UUID playerId) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        Session session = sessions.get(checkedPlayer);
        if (session == null
                || session.team().isEmpty()
                || session.classId().isEmpty()) {
            return Optional.empty();
        }
        GameInstance game = games.find(session.gameId()).orElse(null);
        if (game == null || game.lifecycle() != GameLifecycleState.RUNNING) {
            cancel(checkedPlayer);
            return Optional.empty();
        }
        TeamId team = session.team().orElseThrow();
        games.assignParticipant(game.id(), checkedPlayer, team);
        sessions.remove(checkedPlayer);
        admittedByGame.computeIfAbsent(
                game.id(), ignored -> new LinkedHashSet<>()).add(checkedPlayer);
        return Optional.of(new CompletedJoin(
                game.id(), team, session.classId().orElseThrow()));
    }

    public synchronized void markCurrentParticipants(GameInstance game) {
        GameInstance checked = Objects.requireNonNull(game, "game");
        admittedByGame.computeIfAbsent(
                checked.id(), ignored -> new LinkedHashSet<>())
                .addAll(checked.participants());
    }

    public synchronized boolean cancel(UUID playerId) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        Session removed = sessions.remove(checkedPlayer);
        if (removed == null) {
            return false;
        }
        games.findByPlayer(checkedPlayer)
                .filter(game -> game.id().equals(removed.gameId()))
                .ifPresent(ignored -> games.releasePlayer(checkedPlayer));
        return true;
    }

    public synchronized void clearGame(UUID gameId) {
        UUID checkedGame = Objects.requireNonNull(gameId, "gameId");
        Set<UUID> staged = new LinkedHashSet<>();
        sessions.forEach((playerId, session) -> {
            if (session.gameId().equals(checkedGame)) {
                staged.add(playerId);
            }
        });
        staged.forEach(this::cancel);
        admittedByGame.remove(checkedGame);
    }

    public synchronized void clear() {
        Set<UUID> staged = Set.copyOf(sessions.keySet());
        staged.forEach(this::cancel);
        admittedByGame.clear();
    }

    public enum BeginResult {
        STARTED,
        ALREADY_STAGING,
        ALREADY_IN_GAME,
        ALREADY_PARTICIPATED,
        LATE_JOINING_DISABLED,
        PHASE_LOCKED,
        GAME_FULL,
        GAME_UNAVAILABLE
    }

    public enum SelectionResult {
        SELECTED,
        NO_SESSION,
        GAME_UNAVAILABLE
    }

    public record Session(
            UUID gameId,
            Optional<TeamId> team,
            Optional<ClassId> classId
    ) {
        public Session {
            Objects.requireNonNull(gameId, "gameId");
            team = Objects.requireNonNull(team, "team");
            classId = Objects.requireNonNull(classId, "classId");
        }

        public boolean ready() {
            return team.isPresent() && classId.isPresent();
        }
    }

    public record CompletedJoin(
            UUID gameId,
            TeamId team,
            ClassId classId
    ) {
        public CompletedJoin {
            Objects.requireNonNull(gameId, "gameId");
            Objects.requireNonNull(team, "team");
            Objects.requireNonNull(classId, "classId");
        }
    }
}
