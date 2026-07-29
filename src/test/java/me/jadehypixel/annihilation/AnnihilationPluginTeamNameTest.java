package me.jadehypixel.annihilation;

import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AnnihilationPluginTeamNameTest {
    @Test
    void everySupportedTeamHasAScoreboardIdentifier() {
        Arrays.stream(TeamId.values()).forEach(team ->
                assertDoesNotThrow(() ->
                        AnnihilationPlugin.scoreboardTeamName(team)));

        assertEquals(
                "annihilation_yellow",
                AnnihilationPlugin.scoreboardTeamName(TeamId.YELLOW));
        assertEquals(
                "annihilation_green",
                AnnihilationPlugin.scoreboardTeamName(TeamId.GREEN));
    }
}
