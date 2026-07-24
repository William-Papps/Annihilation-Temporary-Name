package me.jadehypixel.annihilation.visibility;

import net.kyori.adventure.text.Component;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HealthDisplaySessionTest {
    private ServerMock server;
    private PlayerMock viewer;
    private PlayerMock first;
    private PlayerMock second;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MockBukkit.createMockPlugin("AnnihilationPlugin");
        viewer = server.addPlayer("Viewer");
        first = server.addPlayer("First");
        second = server.addPlayer("Second");
        viewer.setScoreboard(server.getScoreboardManager().getNewScoreboard());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void refreshesVisibleScoresAndResetsEntriesThatLeave() {
        HealthDisplaySession session = new HealthDisplaySession(
                viewer, "test_health", Component.text("health"));

        session.refresh(List.of(first, second), player -> player.equals(first), ignored -> 7);
        assertEquals(7, session.objective().getScore(first.getName()).getScore());
        assertFalse(session.objective().getScore(second.getName()).isScoreSet());

        session.refresh(List.of(first, second), player -> player.equals(second), ignored -> 11);
        assertFalse(session.objective().getScore(first.getName()).isScoreSet());
        assertEquals(11, session.objective().getScore(second.getName()).getScore());
    }

    @Test
    void closeRestoresThePreviousBelowNameObjective() {
        Scoreboard scoreboard = viewer.getScoreboard();
        Objective previous = scoreboard.registerNewObjective(
                "previous", Criteria.DUMMY, Component.text("previous"));
        previous.setDisplaySlot(DisplaySlot.BELOW_NAME);
        HealthDisplaySession session = new HealthDisplaySession(
                viewer, "test_health", Component.text("health"));

        session.close();
        session.close();

        assertNull(scoreboard.getObjective("test_health"));
        assertSame(previous, scoreboard.getObjective(DisplaySlot.BELOW_NAME));
        assertThrows(IllegalStateException.class, session::objective);
    }

    @Test
    void refreshRebindsAfterPluginReplacesViewerScoreboard() {
        HealthDisplaySession session = new HealthDisplaySession(
                viewer, "test_health", Component.text("health"));
        Scoreboard discarded = viewer.getScoreboard();
        Scoreboard replacement = server.getScoreboardManager().getNewScoreboard();
        Objective replacementPrevious = replacement.registerNewObjective(
                "replacement_previous", Criteria.DUMMY, Component.text("previous"));
        replacementPrevious.setDisplaySlot(DisplaySlot.BELOW_NAME);
        viewer.setScoreboard(replacement);

        session.refresh(List.of(first), ignored -> true, ignored -> 9);

        assertNull(discarded.getObjective("test_health"));
        Objective rebound = replacement.getObjective("test_health");
        assertNotNull(rebound);
        assertEquals(9, rebound.getScore(first.getName()).getScore());
        assertEquals(DisplaySlot.BELOW_NAME, rebound.getDisplaySlot());

        session.close();

        assertNull(replacement.getObjective("test_health"));
        assertSame(replacementPrevious, replacement.getObjective(DisplaySlot.BELOW_NAME));
    }
}
