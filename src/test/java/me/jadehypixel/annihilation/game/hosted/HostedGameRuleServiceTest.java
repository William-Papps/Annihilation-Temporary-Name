package me.jadehypixel.annihilation.game.hosted;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.game.modifier.GameModifierRegistry;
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
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostedGameRuleServiceTest {
    private static final ClassId CIVILIAN = ClassId.of("civilian");
    private static final ClassId SCOUT = ClassId.of("scout");

    @Test
    void customNexusAndTemporaryKitRulesStayInsideHostedInstance() {
        Harness harness = new Harness(
                game -> HostedGameRuleService.RuntimeResult.UNAVAILABLE);
        UUID host = UUID.randomUUID();
        GameInstance hosted = harness.hosted(host);
        GameInstance publicGame = harness.publicGame();

        assertEquals(
                HostedGameRuleService.ChangeResult.UPDATED,
                harness.rules.setNexusHealth(host, hosted.id(), 150));
        assertEquals(
                HostedGameRuleService.ChangeResult.UPDATED,
                harness.rules.setAllKitsUnlocked(
                        host, hosted.id(), true));
        harness.rules.setBanMode(
                host, hosted.id(), KitBanMode.HOST_SELECTED);
        assertEquals(
                HostedGameRuleService.ChangeResult.ADDED,
                harness.rules.toggleHostBan(
                        host, hosted.id(), SCOUT));

        assertEquals(150, hosted.nexuses()
                .require(TeamId.RED).startingHealth());
        assertEquals(75, publicGame.nexuses()
                .require(TeamId.RED).startingHealth());
        assertTrue(hosted.kitRules().permits(
                ClassId.of("acrobat"), false));
        assertFalse(hosted.kitRules().permits(SCOUT, true));
        assertTrue(publicGame.kitRules().permits(SCOUT, true));
    }

    @Test
    void captainBansAreGlobalUniqueAndRequireExactConfirmation() {
        Harness harness = new Harness(
                game -> HostedGameRuleService.RuntimeResult.UNAVAILABLE);
        UUID host = UUID.randomUUID();
        UUID blue = UUID.randomUUID();
        GameInstance game = harness.hosted(host);
        harness.games.assignStagingParticipant(game.id(), blue);
        harness.rules.assignTeam(host, game.id(), host, TeamId.RED);
        harness.rules.assignTeam(host, game.id(), blue, TeamId.BLUE);
        harness.rules.assignCaptain(host, game.id(), TeamId.RED, host);
        harness.rules.assignCaptain(host, game.id(), TeamId.BLUE, blue);

        assertEquals(
                HostedGameRuleService.ChangeResult.ADDED,
                harness.rules.toggleCaptainBan(
                        host, game.id(), SCOUT));
        assertEquals(
                HostedGameRuleService.ChangeResult.DUPLICATE_BAN,
                harness.rules.toggleCaptainBan(
                        blue, game.id(), SCOUT));
        assertEquals(
                HostedGameRuleService.ChangeResult.CONFIRMED,
                harness.rules.confirmCaptainBans(host, game.id()));
        assertEquals(
                HostedGameRuleService.ChangeResult.ADDED,
                harness.rules.toggleCaptainBan(
                        blue, game.id(), ClassId.of("acrobat")));
        assertEquals(
                HostedGameRuleService.ChangeResult.CONFIRMED,
                harness.rules.confirmCaptainBans(blue, game.id()));

        assertTrue(game.kitBans().ready(
                Set.of(TeamId.RED, TeamId.BLUE)));
        assertEquals(
                Set.of(SCOUT, ClassId.of("acrobat")),
                game.kitRules().bannedKits());
    }

    @Test
    void startValidationIsFailClosedUntilRuntimeAcceptsInstance() {
        Harness unavailable = new Harness(
                game -> HostedGameRuleService.RuntimeResult.UNAVAILABLE);
        UUID host = UUID.randomUUID();
        UUID blue = UUID.randomUUID();
        GameInstance game = unavailable.hosted(host);
        unavailable.games.assignStagingParticipant(game.id(), blue);
        unavailable.rules.assignTeam(
                host, game.id(), host, TeamId.RED);
        unavailable.rules.assignTeam(
                host, game.id(), blue, TeamId.BLUE);
        unavailable.rules.setBanMode(
                host, game.id(), KitBanMode.NONE);

        HostedGameRuleService.StartResult blocked =
                unavailable.rules.start(host, game.id(), false);

        assertEquals(
                HostedGameRuleService.StartStatus.RUNTIME_UNAVAILABLE,
                blocked.status());
        assertEquals(GameLifecycleState.LOBBY, game.lifecycle());

        Harness available = new Harness(
                candidate -> HostedGameRuleService.RuntimeResult.STARTED);
        UUID secondHost = UUID.randomUUID();
        GameInstance second = available.hosted(secondHost);
        available.rules.setBanMode(
                secondHost, second.id(), KitBanMode.NONE);

        assertEquals(
                HostedGameRuleService.StartStatus.STARTED,
                available.rules.start(
                        secondHost, second.id(), true).status());
        assertEquals(GameLifecycleState.RUNNING, second.lifecycle());
        assertEquals(
                HostedGameRuleService.ChangeResult.SETTINGS_LOCKED,
                available.rules.setNexusHealth(
                        secondHost, second.id(), 100));
    }

    @Test
    void customValuesAndBanCountsUseConfiguredBounds() {
        Harness harness = new Harness(
                game -> HostedGameRuleService.RuntimeResult.UNAVAILABLE);
        UUID host = UUID.randomUUID();
        GameInstance game = harness.hosted(host);

        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> harness.rules.setNexusHealth(
                        host, game.id(), 1001));
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> harness.rules.setBansPerTeam(
                        host, game.id(), 6));
    }

    @Test
    void runningLateJoinCanSelectOnlyAnInstancePermittedKit() {
        Harness harness = new Harness(
                game -> HostedGameRuleService.RuntimeResult.STARTED);
        UUID host = UUID.randomUUID();
        GameInstance game = harness.hosted(host);
        harness.rules.setBanMode(host, game.id(), KitBanMode.NONE);
        harness.rules.setAllKitsUnlocked(host, game.id(), true);
        harness.rules.assignTeam(
                host, game.id(), host, TeamId.RED);
        game.transitionTo(
                GameLifecycleState.RUNNING,
                Instant.parse("2026-07-29T00:00:00Z"));

        assertEquals(
                HostedGameRuleService.ChangeResult.UPDATED,
                harness.rules.selectLateJoinKit(
                        host, game.id(), SCOUT));
        assertEquals(
                SCOUT,
                game.kitRules().selections().get(host));
    }

    @Test
    void stagedHostedTeamsCanOnlyBeAssignedByTheHost() {
        Harness harness = new Harness(
                game -> HostedGameRuleService.RuntimeResult.UNAVAILABLE);
        UUID host = UUID.randomUUID();
        UUID guest = UUID.randomUUID();
        GameInstance game = harness.hosted(host);
        harness.games.assignStagingParticipant(game.id(), guest);

        assertEquals(
                HostedGameRuleService.ChangeResult.UPDATED,
                harness.rules.assignTeam(
                        host, game.id(), host, TeamId.RED));
        assertEquals(
                HostedGameRuleService.ChangeResult.UPDATED,
                harness.rules.assignTeam(
                        host, game.id(), guest, TeamId.BLUE));
        assertEquals(
                TeamId.RED,
                game.teams().teamOf(host).orElseThrow());
        assertEquals(
                TeamId.BLUE,
                game.teams().teamOf(guest).orElseThrow());
    }

    @Test
    void administratorCanAuthoritativelyAssignAHostedParticipant() {
        Harness harness = new Harness(
                game -> HostedGameRuleService.RuntimeResult.UNAVAILABLE);
        UUID host = UUID.randomUUID();
        UUID administrator = UUID.randomUUID();
        UUID target = UUID.randomUUID();
        GameInstance game = harness.hosted(host);
        harness.games.assignStagingParticipant(
                game.id(), target);

        assertEquals(
                HostedGameRuleService.ChangeResult.UPDATED,
                harness.rules.assignTeam(
                        administrator,
                        game.id(),
                        target,
                        TeamId.BLUE,
                        true));
        assertEquals(
                TeamId.BLUE,
                game.teams().teamOf(target).orElseThrow());
    }

    @Test
    void assignmentRejectsAThirdPlayerLead() {
        Harness harness = new Harness(
                game -> HostedGameRuleService.RuntimeResult.UNAVAILABLE);
        UUID host = UUID.randomUUID();
        GameInstance game = harness.hosted(host);
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();
        harness.games.assignStagingParticipant(game.id(), second);
        harness.games.assignStagingParticipant(game.id(), third);

        assertEquals(
                HostedGameRuleService.ChangeResult.UPDATED,
                harness.rules.assignTeam(
                        host, game.id(), host, TeamId.RED));
        assertEquals(
                HostedGameRuleService.ChangeResult.UPDATED,
                harness.rules.assignTeam(
                        host, game.id(), second, TeamId.RED));
        assertEquals(
                HostedGameRuleService.ChangeResult.TEAM_FULL,
                harness.rules.assignTeam(
                        host, game.id(), third, TeamId.RED));
    }

    private static final class Harness {
        private final GameInstanceManager games =
                new GameInstanceManager();
        private final MapTemplateRegistry maps = maps();
        private final HostedGameSettings settings =
                new HostedGameSettings(
                        true, 10, 1, Duration.ZERO,
                        Duration.ofMinutes(5), GameVisibility.PUBLIC,
                        Duration.ofMinutes(5), Duration.ofSeconds(30));
        private final HostedGameRuleService rules;

        private Harness(HostedGameRuleService.RuntimeGateway runtime) {
            rules = new HostedGameRuleService(
                    games,
                    maps,
                    () -> settings,
                    GameModifierRegistry.standard(),
                    classId -> Set.of(
                            CIVILIAN,
                            SCOUT,
                            ClassId.of("acrobat")).contains(classId),
                    (player, classId) -> classId.equals(CIVILIAN),
                    game -> true,
                    runtime,
                    Clock.fixed(
                            Instant.parse("2026-07-29T00:00:00Z"),
                            ZoneOffset.UTC));
        }

        private GameInstance hosted(UUID host) {
            GameInstance game = GameInstance.builder(GameCategory.HOSTED)
                    .displayId("hosted-" + UUID.randomUUID())
                    .mapTemplateId("siege-1v1")
                    .worldId("hosted-" + UUID.randomUUID())
                    .hostId(host)
                    .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                    .startingNexusHealth(75)
                    .kitBanMode(KitBanMode.TEAM_CAPTAINS)
                    .lifecycle(GameLifecycleState.LOBBY)
                    .build();
            games.register(game);
            games.assignStagingParticipant(game.id(), host);
            return game;
        }

        private GameInstance publicGame() {
            GameInstance game = GameInstance.builder(GameCategory.PUBLIC)
                    .displayId("public-" + UUID.randomUUID())
                    .mapTemplateId("siege-1v1")
                    .worldId("public-" + UUID.randomUUID())
                    .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                    .startingNexusHealth(75)
                    .lifecycle(GameLifecycleState.LOBBY)
                    .build();
            games.register(game);
            return game;
        }
    }

    private static MapTemplateRegistry maps() {
        GameMapDefinition definition = new GameMapDefinition(
                "siege-1v1",
                "Siege 1v1",
                "annihilation_siege_1v1",
                new MapPoint(0.5D, 65.0D, 0.5D),
                List.of(MapRegion.verticalColumn(-20, 20, -20, 20)),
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
