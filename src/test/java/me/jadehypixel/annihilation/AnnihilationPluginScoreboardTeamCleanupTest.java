package me.jadehypixel.annihilation;

import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnnihilationPluginScoreboardTeamCleanupTest {
    private Scoreboard scoreboard;

    @BeforeEach
    void setUp() {
        scoreboard = MockBukkit.mock()
                .getScoreboardManager()
                .getMainScoreboard();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void removesPersistedPluginEntriesWithoutTouchingOtherTeams() {
        Team red = scoreboard.registerNewTeam("annihilation_red");
        Team hosted = scoreboard.registerNewTeam("anni_t_123456_r");
        Team unrelated = scoreboard.registerNewTeam("unrelated");
        red.addEntry("PlayerOne");
        hosted.addEntry("PlayerTwo");
        unrelated.addEntry("PlayerOne");

        AnnihilationPlugin.clearPluginScoreboardTeamEntries(scoreboard);

        assertFalse(red.hasEntry("PlayerOne"));
        assertFalse(hosted.hasEntry("PlayerTwo"));
        assertTrue(unrelated.hasEntry("PlayerOne"));
    }
}
