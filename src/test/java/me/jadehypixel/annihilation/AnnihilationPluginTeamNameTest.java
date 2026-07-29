package me.jadehypixel.annihilation;

import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    @Test
    void instanceTeamNamesSeparateEqualColoursAcrossGames() {
        UUID first = UUID.fromString(
                "11111111-1111-1111-1111-111111111111");
        UUID second = UUID.fromString(
                "22222222-2222-2222-2222-222222222222");

        String firstRed = AnnihilationPlugin
                .instanceScoreboardTeamName(first, TeamId.RED);
        String secondRed = AnnihilationPlugin
                .instanceScoreboardTeamName(second, TeamId.RED);

        assertTrue(firstRed.length() <= 16);
        assertTrue(secondRed.length() <= 16);
        assertNotEquals(firstRed, secondRed);
    }
}
