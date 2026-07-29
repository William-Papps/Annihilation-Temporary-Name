package me.jadehypixel.annihilation.game.hosted;

import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameTaskScope;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.map.GameWorldManager;
import me.jadehypixel.annihilation.map.HostedAuxiliaryWorldManager;
import me.jadehypixel.annihilation.map.MapTemplate;
import me.jadehypixel.annihilation.map.MapTemplateRegistry;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Application service for Hosted draft confirmation, lobby membership,
 * host-scoped settings, reconnect grace and isolated instance cleanup.
 */
public final class HostedGameService implements AutoCloseable {
    private HostedGameSettings settings;
    private final HostedGameDraftService drafts;
    private final GameInstanceManager games;
    private final MapTemplateRegistry maps;
    private final Provisioning provisioning;
    private final LobbyCleanup lobbyCleanup;
    private final Scheduler scheduler;
    private final Predicate<UUID> online;
    private final Clock clock;
    private final Map<UUID, Instant> lastCreationByHost =
            new LinkedHashMap<>();
    private final Map<UUID, HostDeadline> hostDeadlines =
            new LinkedHashMap<>();

    public HostedGameService(
            HostedGameSettings settings,
            HostedGameDraftService drafts,
            GameInstanceManager games,
            MapTemplateRegistry maps,
            Provisioning provisioning,
            LobbyCleanup lobbyCleanup,
            Scheduler scheduler,
            Predicate<UUID> online,
            Clock clock,
            int startingNexusHealth
    ) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.drafts = Objects.requireNonNull(drafts, "drafts");
        this.games = Objects.requireNonNull(games, "games");
        this.maps = Objects.requireNonNull(maps, "maps");
        this.provisioning = Objects.requireNonNull(
                provisioning, "provisioning");
        this.lobbyCleanup = Objects.requireNonNull(
                lobbyCleanup, "lobbyCleanup");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.online = Objects.requireNonNull(online, "online");
        this.clock = Objects.requireNonNull(clock, "clock");
        if (startingNexusHealth < 1) {
            throw new IllegalArgumentException(
                    "startingNexusHealth must be positive");
        }
    }

    public synchronized DraftStart beginDraft(UUID hostId) {
        UUID checkedHost = Objects.requireNonNull(hostId, "hostId");
        DraftStartStatus status = creationAvailability(checkedHost, false);
        if (status != DraftStartStatus.STARTED) {
            return new DraftStart(status, Optional.empty());
        }
        return new DraftStart(
                DraftStartStatus.STARTED,
                Optional.of(drafts.begin(checkedHost)));
    }

    public synchronized CreationResult confirm(
            UUID hostId,
            UUID draftId,
            long expectedRevision
    ) {
        UUID checkedHost = Objects.requireNonNull(hostId, "hostId");
        HostedGameDraftService.Snapshot draft;
        try {
            draft = drafts.requireCurrent(
                    checkedHost, draftId, expectedRevision);
        } catch (HostedGameDraftService.StaleDraftException exception) {
            return CreationResult.failure(
                    CreationStatus.STALE_DRAFT, Duration.ZERO, exception);
        }
        if (!draft.complete()) {
            return CreationResult.failure(
                    CreationStatus.INCOMPLETE_DRAFT,
                    Duration.ZERO,
                    null);
        }

        DraftStartStatus availability =
                creationAvailability(checkedHost, true);
        CreationStatus blocked = switch (availability) {
            case STARTED -> null;
            case DISABLED -> CreationStatus.DISABLED;
            case GLOBAL_LIMIT -> CreationStatus.GLOBAL_LIMIT;
            case PLAYER_LIMIT -> CreationStatus.PLAYER_LIMIT;
            case ALREADY_IN_GAME -> CreationStatus.ALREADY_IN_GAME;
            case CREATION_COOLDOWN ->
                    CreationStatus.CREATION_COOLDOWN;
        };
        if (blocked != null) {
            return CreationResult.failure(
                    blocked,
                    creationCooldownRemaining(checkedHost),
                    null);
        }

        MapTemplate map = maps.requireAvailable(
                draft.mapId().orElseThrow());
        UUID gameId = UUID.randomUUID();
        String displayId = "hosted-"
                + gameId.toString().replace("-", "");
        GameInstance game = GameInstance.builder(GameCategory.HOSTED)
                .id(gameId)
                .displayId(displayId)
                .mapTemplateId(map.id())
                .worldId(GameWorldManager.worldIdFor(map.id(), gameId))
                .stagingWorldId(
                        HostedAuxiliaryWorldManager.worldIdFor(gameId))
                .bossWorldId(
                        HostedAuxiliaryWorldManager.bossWorldIdFor(gameId))
                .hostId(checkedHost)
                .visibility(draft.visibility())
                .configuredTeams(map.definition().teams().keySet())
                .startingNexusHealth(settings.defaultNexusHealth())
                .kitBanMode(settings.defaultKitBanMode())
                .bansPerTeam(settings.defaultBansPerTeam())
                .allowLateJoining(settings.defaultAllowLateJoining())
                .lifecycle(GameLifecycleState.PREPARING)
                .build();

        boolean registered = false;
        try {
            provisioning.create(game);
            registered = true;
            games.assignStagingParticipant(game.id(), checkedHost);
            game.transitionTo(GameLifecycleState.LOBBY, clock.instant());
            drafts.remove(checkedHost, draft.id(), draft.revision());
            lastCreationByHost.put(checkedHost, clock.instant());
            return CreationResult.created(game);
        } catch (RuntimeException failure) {
            RuntimeException combined = failure;
            if (registered || games.find(game.id()).isPresent()) {
                games.findByPlayer(checkedHost)
                        .filter(owner -> owner.id().equals(game.id()))
                        .ifPresent(ignored ->
                                games.releasePlayer(checkedHost));
                if (!game.lifecycle().terminal()) {
                    try {
                        game.transitionTo(
                                GameLifecycleState.FAILED, clock.instant());
                    } catch (RuntimeException transitionFailure) {
                        combined.addSuppressed(transitionFailure);
                    }
                }
                try {
                    provisioning.destroy(game.id());
                } catch (RuntimeException cleanupFailure) {
                    combined.addSuppressed(cleanupFailure);
                }
            }
            return CreationResult.failure(
                    CreationStatus.PROVISION_FAILED,
                    Duration.ZERO,
                    combined);
        }
    }

    public synchronized JoinStatus joinLobby(
            UUID playerId,
            UUID gameId,
            boolean visibilityBypass
    ) {
        UUID checkedPlayer = Objects.requireNonNull(
                playerId, "playerId");
        GameInstance game = games.find(
                Objects.requireNonNull(gameId, "gameId")).orElse(null);
        if (game == null
                || game.category() != GameCategory.HOSTED
                || game.lifecycle() != GameLifecycleState.LOBBY) {
            return JoinStatus.UNAVAILABLE;
        }
        if (!game.canView(checkedPlayer, visibilityBypass)) {
            return JoinStatus.NOT_ALLOWED;
        }
        Optional<GameInstance> owner = games.findByPlayer(checkedPlayer);
        if (owner.isPresent()
                && !owner.orElseThrow().id().equals(game.id())) {
            return JoinStatus.ALREADY_IN_GAME;
        }
        games.assignStagingParticipant(game.id(), checkedPlayer);
        game.hostId()
                .filter(checkedPlayer::equals)
                .ifPresent(ignored -> cancelHostDeadline(game.id()));
        return JoinStatus.JOINED;
    }

    public synchronized RunningJoinStatus joinRunning(
            UUID playerId,
            UUID gameId,
            boolean visibilityBypass
    ) {
        return joinRunning(
                playerId, gameId, visibilityBypass, false);
    }

    public synchronized RunningJoinStatus joinRunning(
            UUID playerId,
            UUID gameId,
            boolean visibilityBypass,
            boolean lateJoinBypass
    ) {
        UUID checkedPlayer = Objects.requireNonNull(
                playerId, "playerId");
        GameInstance game = games.find(
                Objects.requireNonNull(gameId, "gameId"))
                .orElse(null);
        if (game == null
                || game.category() != GameCategory.HOSTED
                || game.lifecycle() != GameLifecycleState.RUNNING) {
            return RunningJoinStatus.UNAVAILABLE;
        }
        if (!game.allowLateJoining() && !lateJoinBypass) {
            return RunningJoinStatus.LATE_JOINING_DISABLED;
        }
        if (!game.canView(checkedPlayer, visibilityBypass)) {
            return RunningJoinStatus.NOT_ALLOWED;
        }
        Optional<GameInstance> owner = games.findByPlayer(
                checkedPlayer);
        if (owner.isPresent()
                && !owner.orElseThrow().id().equals(game.id())) {
            return RunningJoinStatus.ALREADY_IN_GAME;
        }
        if (game.rejoins().find(checkedPlayer).isPresent()) {
            return RunningJoinStatus.REJOIN_REQUIRED;
        }
        games.assignStagingParticipant(game.id(), checkedPlayer);
        return RunningJoinStatus.JOINED;
    }

    public synchronized void leaveLobby(UUID playerId) {
        games.releasePlayer(Objects.requireNonNull(playerId, "playerId"));
    }

    /**
     * Closes an unstarted Hosted game after its final member explicitly
     * leaves. Disconnects remain governed by host reconnect grace.
     */
    public synchronized boolean closeIfEmptyLobby(UUID gameId) {
        GameInstance game = games.find(
                Objects.requireNonNull(gameId, "gameId"))
                .filter(candidate ->
                        candidate.category() == GameCategory.HOSTED)
                .filter(candidate ->
                        candidate.lifecycle() == GameLifecycleState.LOBBY)
                .orElse(null);
        if (game == null
                || !game.participants().isEmpty()
                || !game.spectators().isEmpty()) {
            return false;
        }
        destroy(game);
        return true;
    }

    /**
     * Closes an unstarted Hosted game when none of its retained members are
     * currently connected. Retained membership still supports reconnects
     * while at least one player remains online.
     */
    public synchronized boolean closeIfNoOnlineLobbyPlayers(UUID gameId) {
        GameInstance game = games.find(
                        Objects.requireNonNull(gameId, "gameId"))
                .filter(candidate ->
                        candidate.category() == GameCategory.HOSTED)
                .filter(candidate ->
                        candidate.lifecycle() == GameLifecycleState.LOBBY)
                .orElse(null);
        if (game == null) {
            return false;
        }
        boolean anyoneOnline = java.util.stream.Stream.concat(
                        game.participants().stream(),
                        game.spectators().stream())
                .anyMatch(online);
        if (anyoneOnline) {
            return false;
        }
        destroy(game);
        return true;
    }

    public synchronized List<GameInstance> hostedBy(UUID hostId) {
        UUID checkedHost = Objects.requireNonNull(hostId, "hostId");
        return games.games(GameCategory.HOSTED).stream()
                .filter(game -> game.hostId()
                        .filter(checkedHost::equals).isPresent())
                .filter(game -> !game.lifecycle().terminal())
                .toList();
    }

    public synchronized Optional<GameInstance> controlledBy(UUID hostId) {
        UUID checkedHost = Objects.requireNonNull(hostId, "hostId");
        Optional<GameInstance> current = games.findByPlayer(checkedHost)
                .filter(game -> game.category() == GameCategory.HOSTED)
                .filter(game -> game.hostId()
                        .filter(checkedHost::equals).isPresent());
        if (current.isPresent()) {
            return current;
        }
        List<GameInstance> hosted = hostedBy(checkedHost);
        return hosted.size() == 1
                ? Optional.of(hosted.getFirst())
                : Optional.empty();
    }

    public synchronized Optional<GameInstance> currentHosted(UUID playerId) {
        return games.findByPlayer(Objects.requireNonNull(
                        playerId, "playerId"))
                .filter(game -> game.category() == GameCategory.HOSTED)
                .filter(game -> !game.lifecycle().terminal());
    }

    public synchronized HostChangeStatus setVisibility(
            UUID hostId,
            UUID gameId,
            GameVisibility visibility
    ) {
        GameInstance game = editableHostedGame(hostId, gameId);
        if (game == null) {
            return hostChangeFailure(hostId, gameId);
        }
        game.setVisibility(Objects.requireNonNull(
                visibility, "visibility"));
        return HostChangeStatus.UPDATED;
    }

    public synchronized HostChangeStatus allow(
            UUID hostId,
            UUID gameId,
            UUID playerId
    ) {
        GameInstance game = whitelistManageableHostedGame(
                hostId, gameId);
        if (game == null) {
            return hostChangeFailure(hostId, gameId);
        }
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        if (game.hostId().filter(checkedPlayer::equals).isPresent()
                || game.whitelist().contains(checkedPlayer)) {
            return HostChangeStatus.NO_CHANGE;
        }
        game.allow(checkedPlayer);
        return HostChangeStatus.UPDATED;
    }

    public synchronized HostChangeStatus disallow(
            UUID hostId,
            UUID gameId,
            UUID playerId
    ) {
        GameInstance game = whitelistManageableHostedGame(
                hostId, gameId);
        if (game == null) {
            return hostChangeFailure(hostId, gameId);
        }
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        if (!game.whitelist().contains(checkedPlayer)) {
            return HostChangeStatus.NO_CHANGE;
        }
        game.disallow(checkedPlayer);
        return HostChangeStatus.UPDATED;
    }

    public synchronized Set<UUID> whitelist(
            UUID hostId,
            UUID gameId
    ) {
        GameInstance game = requireHostedBy(hostId, gameId);
        return game.whitelist();
    }

    public synchronized CancelStatus cancel(
            UUID hostId,
            UUID gameId
    ) {
        GameInstance game;
        try {
            game = requireHostedBy(hostId, gameId);
        } catch (IllegalArgumentException exception) {
            return CancelStatus.NOT_HOST;
        }
        if (game.lifecycle() != GameLifecycleState.PREPARING
                && game.lifecycle() != GameLifecycleState.LOBBY) {
            return CancelStatus.SETTINGS_LOCKED;
        }
        destroy(game);
        return CancelStatus.CANCELLED;
    }

    public synchronized void hostDisconnected(UUID hostId) {
        UUID checkedHost = Objects.requireNonNull(hostId, "hostId");
        for (GameInstance game : hostedBy(checkedHost)) {
            if (game.lifecycle() != GameLifecycleState.LOBBY
                    || hostDeadlines.containsKey(game.id())) {
                continue;
            }
            GameTaskScope.CancellableTask task = scheduler.schedule(
                    settings.hostReconnectGrace(),
                    () -> expireHostGrace(game));
            game.tasks().track(task);
            hostDeadlines.put(
                    game.id(), new HostDeadline(game, task));
        }
    }

    public synchronized void hostConnected(UUID hostId) {
        UUID checkedHost = Objects.requireNonNull(hostId, "hostId");
        hostedBy(checkedHost).forEach(game ->
                cancelHostDeadline(game.id()));
    }

    public synchronized int expireDrafts() {
        return drafts.expireInactive();
    }

    public synchronized HostedGameSettings settings() {
        return settings;
    }

    public synchronized void replaceSettings(
            HostedGameSettings settings
    ) {
        HostedGameSettings checked = Objects.requireNonNull(
                settings, "settings");
        this.settings = checked;
        drafts.replaceSettings(
                checked.draftExpiry(),
                checked.defaultVisibility());
    }

    @Override
    public synchronized void close() {
        for (HostDeadline deadline : hostDeadlines.values()) {
            deadline.task().cancel();
            deadline.game().tasks().release(deadline.task());
        }
        hostDeadlines.clear();
        drafts.clear();
        lastCreationByHost.clear();
    }

    private DraftStartStatus creationAvailability(
            UUID hostId,
            boolean includeCooldown
    ) {
        if (!settings.enabled()) {
            return DraftStartStatus.DISABLED;
        }
        if (games.findByPlayer(hostId).isPresent()) {
            return DraftStartStatus.ALREADY_IN_GAME;
        }
        List<GameInstance> hosted = games.games(GameCategory.HOSTED)
                .stream()
                .filter(game -> !game.lifecycle().terminal())
                .toList();
        if (hosted.size() >= settings.maximumActiveGlobal()) {
            return DraftStartStatus.GLOBAL_LIMIT;
        }
        long owned = hosted.stream()
                .filter(game -> game.hostId()
                        .filter(hostId::equals).isPresent())
                .count();
        if (owned >= settings.maximumPerPlayer()) {
            return DraftStartStatus.PLAYER_LIMIT;
        }
        if (includeCooldown
                && !creationCooldownRemaining(hostId).isZero()) {
            return DraftStartStatus.CREATION_COOLDOWN;
        }
        return DraftStartStatus.STARTED;
    }

    private Duration creationCooldownRemaining(UUID hostId) {
        Instant previous = lastCreationByHost.get(hostId);
        if (previous == null || settings.creationCooldown().isZero()) {
            return Duration.ZERO;
        }
        Duration elapsed = Duration.between(previous, clock.instant());
        Duration remaining = settings.creationCooldown().minus(elapsed);
        return remaining.isNegative() || remaining.isZero()
                ? Duration.ZERO
                : remaining;
    }

    private GameInstance editableHostedGame(
            UUID hostId,
            UUID gameId
    ) {
        try {
            GameInstance game = requireHostedBy(hostId, gameId);
            return game.lifecycle() == GameLifecycleState.PREPARING
                    || game.lifecycle() == GameLifecycleState.LOBBY
                    ? game
                    : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private GameInstance whitelistManageableHostedGame(
            UUID hostId,
            UUID gameId
    ) {
        try {
            GameInstance game = requireHostedBy(hostId, gameId);
            return game.lifecycle() == GameLifecycleState.PREPARING
                    || game.lifecycle() == GameLifecycleState.LOBBY
                    || game.lifecycle() == GameLifecycleState.COUNTDOWN
                    || game.lifecycle() == GameLifecycleState.RUNNING
                    ? game
                    : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private HostChangeStatus hostChangeFailure(
            UUID hostId,
            UUID gameId
    ) {
        Optional<GameInstance> game = games.find(gameId);
        if (game.isEmpty()
                || game.orElseThrow().category() != GameCategory.HOSTED) {
            return HostChangeStatus.GAME_UNAVAILABLE;
        }
        if (game.orElseThrow().hostId()
                .filter(hostId::equals).isEmpty()) {
            return HostChangeStatus.NOT_HOST;
        }
        return HostChangeStatus.SETTINGS_LOCKED;
    }

    private GameInstance requireHostedBy(UUID hostId, UUID gameId) {
        UUID checkedHost = Objects.requireNonNull(hostId, "hostId");
        GameInstance game = games.find(
                Objects.requireNonNull(gameId, "gameId"))
                .orElseThrow(() -> new IllegalArgumentException(
                        "Hosted game is unavailable"));
        if (game.category() != GameCategory.HOSTED
                || game.hostId().filter(checkedHost::equals).isEmpty()) {
            throw new IllegalArgumentException(
                    "Player is not the host of this game");
        }
        return game;
    }

    private void expireHostGrace(GameInstance game) {
        synchronized (this) {
            HostDeadline deadline = hostDeadlines.remove(game.id());
            if (deadline == null) {
                return;
            }
            game.tasks().release(deadline.task());
            if (game.lifecycle() != GameLifecycleState.LOBBY
                    || game.hostId().filter(online::test).isPresent()) {
                return;
            }
            destroy(game);
        }
    }

    private void destroy(GameInstance game) {
        cancelHostDeadline(game.id());
        lobbyCleanup.beforeDestroy(game);
        Instant now = clock.instant();
        if (!game.lifecycle().terminal()) {
            if (game.lifecycle() != GameLifecycleState.ENDING) {
                game.transitionTo(GameLifecycleState.ENDING, now);
            }
            game.transitionTo(GameLifecycleState.ENDED, now);
        }
        provisioning.destroy(game.id());
    }

    private void cancelHostDeadline(UUID gameId) {
        HostDeadline deadline = hostDeadlines.remove(gameId);
        if (deadline == null) {
            return;
        }
        deadline.task().cancel();
        deadline.game().tasks().release(deadline.task());
    }

    public enum DraftStartStatus {
        STARTED,
        DISABLED,
        GLOBAL_LIMIT,
        PLAYER_LIMIT,
        ALREADY_IN_GAME,
        CREATION_COOLDOWN
    }

    public enum CreationStatus {
        CREATED,
        DISABLED,
        STALE_DRAFT,
        INCOMPLETE_DRAFT,
        GLOBAL_LIMIT,
        PLAYER_LIMIT,
        CREATION_COOLDOWN,
        ALREADY_IN_GAME,
        PROVISION_FAILED
    }

    public enum JoinStatus {
        JOINED,
        UNAVAILABLE,
        NOT_ALLOWED,
        ALREADY_IN_GAME
    }

    public enum RunningJoinStatus {
        JOINED,
        UNAVAILABLE,
        NOT_ALLOWED,
        ALREADY_IN_GAME,
        LATE_JOINING_DISABLED,
        REJOIN_REQUIRED
    }

    public enum HostChangeStatus {
        UPDATED,
        NO_CHANGE,
        GAME_UNAVAILABLE,
        NOT_HOST,
        SETTINGS_LOCKED
    }

    public enum CancelStatus {
        CANCELLED,
        NOT_HOST,
        SETTINGS_LOCKED
    }

    public record DraftStart(
            DraftStartStatus status,
            Optional<HostedGameDraftService.Snapshot> draft
    ) {
        public DraftStart {
            Objects.requireNonNull(status, "status");
            draft = Objects.requireNonNull(draft, "draft");
        }
    }

    public record CreationResult(
            CreationStatus status,
            Optional<GameInstance> game,
            Duration retryAfter,
            Optional<Throwable> failure
    ) {
        public CreationResult {
            Objects.requireNonNull(status, "status");
            game = Objects.requireNonNull(game, "game");
            retryAfter = Objects.requireNonNull(
                    retryAfter, "retryAfter");
            failure = Objects.requireNonNull(failure, "failure");
        }

        private static CreationResult created(GameInstance game) {
            return new CreationResult(
                    CreationStatus.CREATED,
                    Optional.of(game),
                    Duration.ZERO,
                    Optional.empty());
        }

        private static CreationResult failure(
                CreationStatus status,
                Duration retryAfter,
                Throwable failure
        ) {
            return new CreationResult(
                    status,
                    Optional.empty(),
                    retryAfter,
                    Optional.ofNullable(failure));
        }
    }

    @FunctionalInterface
    public interface LobbyCleanup {
        void beforeDestroy(GameInstance game);
    }

    public interface Provisioning {
        void create(GameInstance game);

        void destroy(UUID gameId);
    }

    @FunctionalInterface
    public interface Scheduler {
        GameTaskScope.CancellableTask schedule(
                Duration delay,
                Runnable action);
    }

    private record HostDeadline(
            GameInstance game,
            GameTaskScope.CancellableTask task
    ) {
        private HostDeadline {
            Objects.requireNonNull(game, "game");
            Objects.requireNonNull(task, "task");
        }
    }
}
