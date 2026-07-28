package me.jadehypixel.annihilation.game.routing;

import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeamQueueServiceTest {
    private final TeamQueueService queues = new TeamQueueService();
    private final UUID scope = UUID.randomUUID();

    @Test
    void preservesFirstInFirstOutOrderPerChosenTeam() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        assertEquals(1, queues.enqueue(
                scope, first, TeamId.BLUE).position());
        assertEquals(2, queues.enqueue(
                scope, second, TeamId.BLUE).position());
        TeamQueueService.QueuedPlayer head = queues
                .peek(scope, TeamId.BLUE).orElseThrow();
        assertEquals(first, head.playerId());
        assertTrue(queues.admit(head));
        assertEquals(second, queues
                .peek(scope, TeamId.BLUE).orElseThrow().playerId());
    }

    @Test
    void changingPreferenceMovesPlayerInsteadOfDuplicatingThem() {
        UUID player = UUID.randomUUID();
        queues.enqueue(scope, player, TeamId.RED);

        TeamQueueService.QueuePosition position = queues.enqueue(
                scope, player, TeamId.BLUE);

        assertEquals(TeamId.BLUE, position.team());
        assertTrue(queues.peek(scope, TeamId.RED).isEmpty());
        assertEquals(1, queues.entries(scope).size());
    }

    @Test
    void scopePromotionKeepsQueueOrder() {
        UUID nextScope = UUID.randomUUID();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        queues.enqueue(scope, first, TeamId.RED);
        queues.enqueue(scope, second, TeamId.RED);

        queues.moveScope(scope, nextScope);

        assertTrue(queues.entries(scope).isEmpty());
        assertEquals(first, queues.peek(
                nextScope, TeamId.RED).orElseThrow().playerId());
        assertFalse(queues.position(second).isEmpty());
    }
}
