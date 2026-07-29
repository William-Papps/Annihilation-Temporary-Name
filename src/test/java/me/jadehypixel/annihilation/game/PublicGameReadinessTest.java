package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublicGameReadinessTest {
    @Test
    void startsWithOneOnlinePlayerOnEachConfiguredTeam() {
        GameInstance game = publicGame();
        UUID red = UUID.randomUUID();
        UUID blue = UUID.randomUUID();
        game.teams().assign(red, TeamId.RED);
        game.teams().assign(blue, TeamId.BLUE);

        assertTrue(PublicGameReadiness.teamsReady(
                game, 1, Set.of(red, blue)::contains));
    }

    @Test
    void ignoresOfflineAssignmentsAndHonorsConfiguredMinimum() {
        GameInstance game = publicGame();
        UUID red = UUID.randomUUID();
        UUID blue = UUID.randomUUID();
        game.teams().assign(red, TeamId.RED);
        game.teams().assign(blue, TeamId.BLUE);

        assertFalse(PublicGameReadiness.teamsReady(
                game, 1, Set.of(red)::contains));
        assertFalse(PublicGameReadiness.teamsReady(
                game, 2, Set.of(red, blue)::contains));
    }

    private static GameInstance publicGame() {
        return GameInstance.builder(GameCategory.PUBLIC)
                .displayId("public-readiness")
                .mapTemplateId("siege-1v1")
                .worldId("public-readiness-world")
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .lifecycle(GameLifecycleState.LOBBY)
                .build();
    }
}
