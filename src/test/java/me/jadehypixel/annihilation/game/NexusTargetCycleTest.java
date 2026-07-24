package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NexusTargetCycleTest {
    private final NexusTargetCycle cycle = new NexusTargetCycle();
    private final List<TeamId> fourTeams = List.of(
            TeamId.RED, TeamId.BLUE, TeamId.YELLOW, TeamId.GREEN);

    @Test
    void defaultsToFirstConfiguredTargetAndCyclesInProviderOrder() {
        assertEquals(TeamId.RED, cycle.currentOrFirst(fourTeams, null));
        assertEquals(TeamId.BLUE, cycle.next(fourTeams, TeamId.RED));
        assertEquals(TeamId.RED, cycle.next(fourTeams, TeamId.GREEN));
    }

    @Test
    void repairsASelectionWhoseTeamIsNotOnTheCurrentMap() {
        assertEquals(TeamId.RED,
                cycle.currentOrFirst(List.of(TeamId.RED, TeamId.BLUE), TeamId.YELLOW));
    }

    @Test
    void rejectsEmptyAndDuplicateTargetSets() {
        assertThrows(IllegalArgumentException.class, () -> cycle.next(List.of(), null));
        assertThrows(IllegalArgumentException.class,
                () -> cycle.next(List.of(TeamId.RED, TeamId.RED), TeamId.RED));
    }
}
