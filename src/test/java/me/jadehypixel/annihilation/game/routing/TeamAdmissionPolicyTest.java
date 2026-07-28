package me.jadehypixel.annihilation.game.routing;

import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeamAdmissionPolicyTest {
    private final TeamAdmissionPolicy policy =
            new TeamAdmissionPolicy(true, 2);

    @Test
    void allowsChosenTeamUpToTwoAheadThenRequiresItsQueue() {
        TeamAdmissionPolicy.Decision red = policy.evaluate(
                TeamId.RED,
                Optional.empty(),
                Map.of(TeamId.RED, 7, TeamId.BLUE, 5),
                Set.of(TeamId.RED, TeamId.BLUE),
                12,
                120);
        TeamAdmissionPolicy.Decision blue = policy.evaluate(
                TeamId.BLUE,
                Optional.empty(),
                Map.of(TeamId.RED, 7, TeamId.BLUE, 5),
                Set.of(TeamId.RED, TeamId.BLUE),
                12,
                120);

        assertFalse(red.accepted());
        assertEquals(
                TeamAdmissionPolicy.Denial.TEAM_QUEUE_REQUIRED,
                red.denial());
        assertTrue(blue.accepted());
    }

    @Test
    void excludesEliminatedTeamsAndHonorsOverallCapacity() {
        assertEquals(
                TeamAdmissionPolicy.Denial.TEAM_ELIMINATED,
                policy.evaluate(
                        TeamId.BLUE,
                        Optional.empty(),
                        Map.of(TeamId.RED, 4, TeamId.BLUE, 0),
                        Set.of(TeamId.RED),
                        4,
                        120).denial());
        assertEquals(
                TeamAdmissionPolicy.Denial.GAME_FULL,
                policy.evaluate(
                        TeamId.RED,
                        Optional.empty(),
                        Map.of(TeamId.RED, 60, TeamId.BLUE, 60),
                        Set.of(TeamId.RED, TeamId.BLUE),
                        120,
                        120).denial());
    }

    @Test
    void switchingTeamsDoesNotConsumeAnotherCapacitySlot() {
        assertTrue(policy.evaluate(
                TeamId.BLUE,
                Optional.of(TeamId.RED),
                Map.of(TeamId.RED, 2, TeamId.BLUE, 1),
                Set.of(TeamId.RED, TeamId.BLUE),
                3,
                3).accepted());
    }
}
