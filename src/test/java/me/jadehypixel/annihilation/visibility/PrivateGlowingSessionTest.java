package me.jadehypixel.annihilation.visibility;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrivateGlowingSessionTest {
    private ServerMock server;
    private PlayerMock viewer;
    private PlayerMock first;
    private PlayerMock second;
    private RecordingPresenter presenter;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        server.addSimpleWorld("world");
        viewer = server.addPlayer("Viewer");
        first = server.addPlayer("First");
        second = server.addPlayer("Second");
        presenter = new RecordingPresenter();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void showsEachUniqueTargetOnlyToTheViewerAndRestoresOnce() {
        PrivateGlowingSession session = new PrivateGlowingSession(
                viewer, List.of(first, first, second), 60, presenter);

        assertEquals(2, session.targetCount());
        assertEquals(List.of("Viewer->First:60", "Viewer->Second:60"), presenter.shown);
        assertFalse(session.isClosed());

        session.close();
        session.close();

        assertTrue(session.isClosed());
        assertEquals(List.of("Viewer->First", "Viewer->Second"), presenter.restored);
    }

    @Test
    void rejectsNonPositiveDuration() {
        assertThrows(IllegalArgumentException.class,
                () -> new PrivateGlowingSession(viewer, List.of(first), 0, presenter));
    }

    private static final class RecordingPresenter implements PrivateGlowingSession.Presenter {
        private final List<String> shown = new ArrayList<>();
        private final List<String> restored = new ArrayList<>();

        @Override
        public void show(Player viewer, LivingEntity target, int durationTicks) {
            shown.add(viewer.getName() + "->" + target.getName() + ":" + durationTicks);
        }

        @Override
        public void restore(Player viewer, LivingEntity target) {
            restored.add(viewer.getName() + "->" + target.getName());
        }
    }
}
