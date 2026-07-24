package me.jadehypixel.annihilation.team;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeamServiceTest {
    @Test
    void relationshipsSupportAllFourTeamsAndDoNotTreatUnassignedPlayersAsEnemies() {
        UUID redOne = UUID.randomUUID();
        UUID redTwo = UUID.randomUUID();
        UUID green = UUID.randomUUID();
        UUID unassigned = UUID.randomUUID();
        Map<UUID, TeamId> teams = Map.of(
                redOne, TeamId.RED,
                redTwo, TeamId.RED,
                green, TeamId.GREEN
        );
        TeamService service = player -> Optional.ofNullable(teams.get(player));

        assertTrue(service.areAllies(redOne, redTwo));
        assertTrue(service.areEnemies(redOne, green));
        assertFalse(service.areEnemies(redOne, unassigned));
        assertFalse(service.areAllies(redOne, unassigned));
    }
}
