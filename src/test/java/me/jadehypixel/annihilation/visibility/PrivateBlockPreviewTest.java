package me.jadehypixel.annihilation.visibility;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrivateBlockPreviewTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock viewer;
    private RecordingPresenter presenter;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        viewer = server.addPlayer("Viewer");
        presenter = new RecordingPresenter();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void replacesAndRestoresOnlyWhenTheBlockOrMaterialChanges() {
        PrivateBlockPreview preview = new PrivateBlockPreview(viewer, presenter);
        Location first = new Location(world, 2.7D, 64.9D, 3.1D);
        Location second = new Location(world, 4.0D, 65.0D, 5.0D);

        preview.show(first, Material.EMERALD_BLOCK);
        preview.show(first, Material.EMERALD_BLOCK);
        preview.show(first, Material.GOLD_BLOCK);
        preview.show(second, Material.DIAMOND_BLOCK);

        assertTrue(preview.isVisible());
        assertEquals(List.of(
                "Viewer:2,64,3:EMERALD_BLOCK",
                "Viewer:2,64,3:GOLD_BLOCK",
                "Viewer:4,65,5:DIAMOND_BLOCK"), presenter.shown);
        assertEquals(List.of(
                "Viewer:2,64,3",
                "Viewer:2,64,3"), presenter.restored);

        preview.hide();
        assertFalse(preview.isVisible());
        assertEquals("Viewer:4,65,5", presenter.restored.getLast());
    }

    @Test
    void closeIsIdempotentAndRejectsFurtherPresentation() {
        PrivateBlockPreview preview = new PrivateBlockPreview(viewer, presenter);
        preview.show(new Location(world, 0.0D, 64.0D, 0.0D), Material.EMERALD_BLOCK);

        preview.close();
        preview.close();

        assertEquals(1, presenter.restored.size());
        assertThrows(IllegalStateException.class, () -> preview.show(
                new Location(world, 1.0D, 64.0D, 0.0D), Material.GOLD_BLOCK));
    }

    @Test
    void rejectsNonBlockPreviewMaterials() {
        PrivateBlockPreview preview = new PrivateBlockPreview(viewer, presenter);

        assertThrows(IllegalArgumentException.class, () -> preview.show(
                new Location(world, 0.0D, 64.0D, 0.0D), Material.PURPLE_DYE));
    }

    private static final class RecordingPresenter implements PrivateBlockPreview.Presenter {
        private final List<String> shown = new ArrayList<>();
        private final List<String> restored = new ArrayList<>();

        @Override
        public void show(Player viewer, Location location, Material material) {
            shown.add(viewer.getName() + ":" + coordinates(location) + ":" + material);
        }

        @Override
        public void restore(Player viewer, Location location) {
            restored.add(viewer.getName() + ":" + coordinates(location));
        }

        private static String coordinates(Location location) {
            return location.getBlockX() + "," + location.getBlockY() + "," + location.getBlockZ();
        }
    }
}
