package me.jadehypixel.annihilation.game.hosted;

import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameTaskScope;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.map.GameMapDefinition;
import me.jadehypixel.annihilation.map.MapBlockPosition;
import me.jadehypixel.annihilation.map.MapPoint;
import me.jadehypixel.annihilation.map.MapRegion;
import me.jadehypixel.annihilation.map.MapTemplate;
import me.jadehypixel.annihilation.map.MapTemplateRegistry;
import me.jadehypixel.annihilation.map.TeamMapDefinition;
import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostedGameServiceTest {
    @Test
    void provisionsOnlyAfterReviewConfirmationAndCreatesIsolatedLobby() {
        Harness harness = new Harness();
        UUID hostId = UUID.randomUUID();

        HostedGameService.DraftStart started =
                harness.service.beginDraft(hostId);
        assertEquals(
                HostedGameService.DraftStartStatus.STARTED,
                started.status());
        assertEquals(0, harness.provisioned.size());
        HostedGameDraftService.Snapshot selected =
                harness.drafts.selectMap(
                        hostId,
                        started.draft().orElseThrow().id(),
                        started.draft().orElseThrow().revision(),
                        "siege-1v1");

        HostedGameService.CreationResult result =
                harness.service.confirm(
                        hostId, selected.id(), selected.revision());

        assertEquals(
                HostedGameService.CreationStatus.CREATED,
                result.status());
        GameInstance game = result.game().orElseThrow();
        assertEquals(GameCategory.HOSTED, game.category());
        assertEquals(GameLifecycleState.LOBBY, game.lifecycle());
        assertFalse(game.rewardPolicy().awardsProgression());
        assertTrue(game.rewardPolicy().recordsHostedStats());
        assertEquals(hostId, game.hostId().orElseThrow());
        assertEquals(Set.of(hostId), game.participants());
        assertTrue(game.worldId().startsWith(
                "anni_siege-1v1_"));
        assertTrue(game.stagingWorldId().orElseThrow()
                .startsWith("anni_lobby_"));
        assertTrue(game.bossWorldId().orElseThrow()
                .startsWith("anni_boss_"));
        assertFalse(game.worldId().equals(
                game.stagingWorldId().orElseThrow()));
        assertFalse(game.worldId().equals(
                game.bossWorldId().orElseThrow()));
        assertEquals(List.of(game.id()), harness.provisioned);
        assertTrue(harness.drafts.current(hostId).isEmpty());
    }

    @Test
    void enforcesInstanceWhitelistAndHostOnlyMutations() {
        Harness harness = new Harness();
        UUID hostId = UUID.randomUUID();
        GameInstance game = harness.create(hostId);
        UUID invitedId = UUID.randomUUID();
        UUID strangerId = UUID.randomUUID();

        assertEquals(
                HostedGameService.HostChangeStatus.UPDATED,
                harness.service.setVisibility(
                        hostId,
                        game.id(),
                        GameVisibility.WHITELISTED));
        assertEquals(
                HostedGameService.JoinStatus.NOT_ALLOWED,
                harness.service.joinLobby(
                        strangerId, game.id(), false));
        assertEquals(
                HostedGameService.HostChangeStatus.UPDATED,
                harness.service.allow(
                        hostId, game.id(), invitedId));
        assertEquals(
                HostedGameService.JoinStatus.JOINED,
                harness.service.joinLobby(
                        invitedId, game.id(), false));
        assertEquals(
                HostedGameService.JoinStatus.JOINED,
                harness.service.joinLobby(
                        strangerId, game.id(), true));
        assertEquals(
                HostedGameService.HostChangeStatus.NOT_HOST,
                harness.service.setVisibility(
                        strangerId,
                        game.id(),
                        GameVisibility.PUBLIC));
        assertEquals(
                HostedGameService.CancelStatus.NOT_HOST,
                harness.service.cancel(strangerId, game.id()));
    }

    @Test
    void cancellationReturnsMembersBeforeDeletingOnlyThatInstance() {
        Harness harness = new Harness();
        UUID hostId = UUID.randomUUID();
        GameInstance game = harness.create(hostId);
        UUID guestId = UUID.randomUUID();
        harness.service.joinLobby(guestId, game.id(), false);

        assertEquals(
                HostedGameService.CancelStatus.CANCELLED,
                harness.service.cancel(hostId, game.id()));

        assertEquals(List.of(game.id()), harness.destroyed);
        assertEquals(List.of(game.id()), harness.cleaned);
        assertTrue(harness.games.find(game.id()).isEmpty());
        assertTrue(harness.games.findByPlayer(hostId).isEmpty());
        assertTrue(harness.games.findByPlayer(guestId).isEmpty());
        assertEquals(GameLifecycleState.ENDED, game.lifecycle());
    }

    @Test
    void finalExplicitLobbyLeaveClosesOnlyTheEmptyHostedGame() {
        Harness harness = new Harness();
        UUID hostId = UUID.randomUUID();
        UUID guestId = UUID.randomUUID();
        GameInstance game = harness.create(hostId);
        assertEquals(
                HostedGameService.JoinStatus.JOINED,
                harness.service.joinLobby(
                        guestId, game.id(), false));

        harness.service.leaveLobby(hostId);
        assertFalse(harness.service.closeIfEmptyLobby(game.id()));
        assertTrue(harness.games.find(game.id()).isPresent());

        harness.service.leaveLobby(guestId);
        assertTrue(harness.service.closeIfEmptyLobby(game.id()));
        assertTrue(harness.games.find(game.id()).isEmpty());
        assertEquals(List.of(game.id()), harness.cleaned);
        assertEquals(List.of(game.id()), harness.destroyed);
    }

    @Test
    void reconnectCancelsHostGraceAndOfflineExpiryCleansLobby() {
        Harness harness = new Harness();
        UUID hostId = UUID.randomUUID();
        GameInstance first = harness.create(hostId);

        harness.service.hostDisconnected(hostId);
        assertEquals(1, harness.scheduler.tasks.size());
        harness.service.hostConnected(hostId);
        harness.scheduler.runAll();
        assertTrue(harness.games.find(first.id()).isPresent());

        harness.service.cancel(hostId, first.id());
        harness.clock.advance(Duration.ofSeconds(31));
        GameInstance second = harness.create(hostId);
        harness.service.hostDisconnected(hostId);
        harness.scheduler.runAll();

        assertTrue(harness.games.find(second.id()).isEmpty());
        assertTrue(harness.destroyed.contains(second.id()));
    }

    @Test
    void successfulCreationCooldownAndGlobalLimitAreEnforced() {
        Harness cooldown = new Harness();
        UUID firstHost = UUID.randomUUID();
        GameInstance first = cooldown.create(firstHost);
        cooldown.service.cancel(firstHost, first.id());
        HostedGameService.DraftStart retry =
                cooldown.service.beginDraft(firstHost);
        HostedGameDraftService.Snapshot retrySelected =
                cooldown.drafts.selectMap(
                        firstHost,
                        retry.draft().orElseThrow().id(),
                        retry.draft().orElseThrow().revision(),
                        "siege-1v1");
        assertEquals(
                HostedGameService.CreationStatus.CREATION_COOLDOWN,
                cooldown.service.confirm(
                        firstHost,
                        retrySelected.id(),
                        retrySelected.revision()).status());

        Harness limited = new Harness(new HostedGameSettings(
                true,
                1,
                1,
                Duration.ZERO,
                Duration.ofMinutes(5),
                GameVisibility.PUBLIC,
                Duration.ofMinutes(5),
                Duration.ofSeconds(30)));
        limited.create(UUID.randomUUID());
        assertEquals(
                HostedGameService.DraftStartStatus.GLOBAL_LIMIT,
                limited.service.beginDraft(UUID.randomUUID()).status());
    }

    @Test
    void runningJoinHonoursVisibilityLateJoinAndRejoinBoundaries() {
        Harness harness = new Harness();
        UUID host = UUID.randomUUID();
        GameInstance game = harness.create(host);
        UUID guest = UUID.randomUUID();
        game.transitionTo(
                GameLifecycleState.RUNNING, harness.clock.instant());

        assertEquals(
                HostedGameService.RunningJoinStatus.JOINED,
                harness.service.joinRunning(
                        guest, game.id(), false));
        assertTrue(game.participants().contains(guest));

        Harness lockedHarness = new Harness();
        UUID lockedHost = UUID.randomUUID();
        GameInstance locked = lockedHarness.create(lockedHost);
        locked.setVisibility(GameVisibility.WHITELISTED);
        locked.setAllowLateJoining(false);
        locked.transitionTo(
                GameLifecycleState.RUNNING,
                lockedHarness.clock.instant());
        UUID administrator = UUID.randomUUID();
        assertEquals(
                HostedGameService.RunningJoinStatus
                        .LATE_JOINING_DISABLED,
                lockedHarness.service.joinRunning(
                        administrator, locked.id(), false));
        assertEquals(
                HostedGameService.RunningJoinStatus.JOINED,
                lockedHarness.service.joinRunning(
                        administrator, locked.id(), true, true));
        assertEquals(
                locked.id(),
                lockedHarness.games.findByPlayer(administrator)
                        .orElseThrow().id());
    }

    @Test
    void runningHostCanManageOnlyTheInstanceWhitelist() {
        Harness harness = new Harness();
        UUID host = UUID.randomUUID();
        UUID invited = UUID.randomUUID();
        GameInstance game = harness.create(host);
        game.setVisibility(GameVisibility.WHITELISTED);
        game.transitionTo(
                GameLifecycleState.RUNNING, harness.clock.instant());

        assertEquals(
                HostedGameService.HostChangeStatus.SETTINGS_LOCKED,
                harness.service.setVisibility(
                        host, game.id(), GameVisibility.PUBLIC));
        assertEquals(
                HostedGameService.CancelStatus.SETTINGS_LOCKED,
                harness.service.cancel(host, game.id()));
        assertEquals(
                HostedGameService.HostChangeStatus.UPDATED,
                harness.service.allow(host, game.id(), invited));
        assertTrue(game.whitelist().contains(invited));
        assertEquals(
                HostedGameService.HostChangeStatus.UPDATED,
                harness.service.disallow(host, game.id(), invited));
        assertFalse(game.whitelist().contains(invited));
    }

    @Test
    void closesLobbyAsSoonAsItsLastOnlineMemberDisconnects() {
        Harness harness = new Harness();
        UUID host = UUID.randomUUID();
        GameInstance game = harness.create(host);

        assertTrue(harness.service.closeIfNoOnlineLobbyPlayers(game.id()));
        assertTrue(harness.games.find(game.id()).isEmpty());
        assertEquals(List.of(game.id()), harness.cleaned);
        assertEquals(List.of(game.id()), harness.destroyed);
    }

    @Test
    void keepsLobbyWhileAnyRetainedMemberIsOnline() {
        Harness harness = new Harness();
        UUID host = UUID.randomUUID();
        GameInstance game = harness.create(host);
        harness.online.add(host);

        assertFalse(harness.service.closeIfNoOnlineLobbyPlayers(game.id()));
        assertTrue(harness.games.find(game.id()).isPresent());
        assertTrue(harness.cleaned.isEmpty());
        assertTrue(harness.destroyed.isEmpty());
    }

    private static final class Harness {
        private final MutableClock clock = new MutableClock();
        private final GameInstanceManager games =
                new GameInstanceManager();
        private final MapTemplateRegistry maps = maps();
        private final HostedGameDraftService drafts;
        private final ManualScheduler scheduler = new ManualScheduler();
        private final List<UUID> provisioned = new ArrayList<>();
        private final List<UUID> destroyed = new ArrayList<>();
        private final List<UUID> cleaned = new ArrayList<>();
        private final Set<UUID> online = new HashSet<>();
        private final HostedGameService service;

        private Harness() {
            this(new HostedGameSettings(
                    true,
                    10,
                    1,
                    Duration.ofSeconds(30),
                    Duration.ofMinutes(5),
                    GameVisibility.PUBLIC,
                    Duration.ofMinutes(5),
                    Duration.ofSeconds(30)));
        }

        private Harness(HostedGameSettings settings) {
            drafts = new HostedGameDraftService(
                    settings.draftExpiry(),
                    settings.defaultVisibility(),
                    mapId -> maps.find(mapId)
                            .filter(MapTemplate::enabled)
                            .isPresent(),
                    clock);
            service = new HostedGameService(
                    settings,
                    drafts,
                    games,
                    maps,
                    new HostedGameService.Provisioning() {
                        @Override
                        public void create(GameInstance game) {
                            games.register(game);
                            provisioned.add(game.id());
                        }

                        @Override
                        public void destroy(UUID gameId) {
                            games.remove(gameId);
                            destroyed.add(gameId);
                        }
                    },
                    game -> {
                        cleaned.add(game.id());
                        game.participants().forEach(
                                games::releasePlayer);
                        game.spectators().forEach(
                                games::releasePlayer);
                    },
                    scheduler,
                    online::contains,
                    clock,
                    75);
        }

        private GameInstance create(UUID hostId) {
            HostedGameDraftService.Snapshot draft =
                    service.beginDraft(hostId).draft().orElseThrow();
            HostedGameDraftService.Snapshot selected =
                    drafts.selectMap(
                            hostId,
                            draft.id(),
                            draft.revision(),
                            "siege-1v1");
            return service.confirm(
                            hostId,
                            selected.id(),
                            selected.revision())
                    .game()
                    .orElseThrow();
        }
    }

    private static final class ManualScheduler
            implements HostedGameService.Scheduler {
        private final List<ManualTask> tasks = new ArrayList<>();

        @Override
        public GameTaskScope.CancellableTask schedule(
                Duration delay,
                Runnable action
        ) {
            ManualTask task = new ManualTask(action);
            tasks.add(task);
            return task;
        }

        private void runAll() {
            List.copyOf(tasks).forEach(ManualTask::run);
            tasks.clear();
        }
    }

    private static final class ManualTask
            implements GameTaskScope.CancellableTask {
        private final Runnable action;
        private boolean cancelled;

        private ManualTask(Runnable action) {
            this.action = action;
        }

        private void run() {
            if (!cancelled) {
                action.run();
            }
        }

        @Override
        public void cancel() {
            cancelled = true;
        }

        @Override
        public boolean isCancelled() {
            return cancelled;
        }
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        private void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            if (!ZoneOffset.UTC.equals(zone)) {
                throw new UnsupportedOperationException(
                        "Only UTC is supported by this test clock");
            }
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private static MapTemplateRegistry maps() {
        GameMapDefinition definition = new GameMapDefinition(
                "siege-1v1",
                "Siege 1v1",
                "annihilation_siege_1v1",
                new MapPoint(0.5D, 65.0D, 0.5D),
                List.of(MapRegion.verticalColumn(
                        -20, 20, -20, 20)),
                255,
                List.of(
                        team(TeamId.RED, -10),
                        team(TeamId.BLUE, 10)),
                List.of());
        MapTemplate template = new MapTemplate(
                definition.id(),
                definition.displayName(),
                "maps/siege-1v1.zip",
                definition,
                true);
        return new MapTemplateRegistry(
                List.of(template), template.id());
    }

    private static TeamMapDefinition team(TeamId team, int x) {
        return new TeamMapDefinition(
                team,
                new MapPoint(x + 0.5D, 65.0D, 0.5D),
                new MapBlockPosition(x, 60, 0),
                List.of(MapRegion.verticalColumn(
                        x - 2, x + 2, -2, 2)));
    }
}
