package me.jadehypixel.annihilation.game.instance;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameBarViewerStateTest {
    @Test
    void viewersRemainSeparatedByInstanceOwnedBarId() {
        GameBarViewerState state = new GameBarViewerState();
        UUID phaseViewer = UUID.randomUUID();
        UUID bossViewer = UUID.randomUUID();

        state.add("phase", phaseViewer);
        state.add("boss", bossViewer);
        state.remove(phaseViewer);

        assertTrue(state.viewers("phase").isEmpty());
        assertEquals(Set.of(bossViewer), state.viewers("boss"));
    }

    @Test
    void replaceDropsStaleViewers() {
        GameBarViewerState state = new GameBarViewerState();
        UUID stale = UUID.randomUUID();
        UUID current = UUID.randomUUID();
        state.add("phase", stale);

        state.replace("phase", Set.of(current));

        assertEquals(Set.of(current), state.viewers("phase"));
    }
}
