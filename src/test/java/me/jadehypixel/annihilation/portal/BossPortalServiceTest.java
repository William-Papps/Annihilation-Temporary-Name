package me.jadehypixel.annihilation.portal;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BossPortalServiceTest {
    private World world;
    private BossPortalService service;
    private BossPortalAnchor anchor;

    @BeforeEach
    void setUp() {
        world = MockBukkit.mock().addSimpleWorld("arena");
        anchor = new BossPortalAnchor(
                "central", world.getName(), world.getUID(), 10, 64, 10);
        service = new BossPortalService(
                Logger.getAnonymousLogger(), ignored -> true, ignored -> {
                });
        service.replaceConfigured(Map.of("central", anchor));
        buildFrameRing();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void opensOnlyConfiguredInteriorAndRestoresExactBlockData() {
        Block center = world.getBlockAt(10, 64, 10);
        center.setType(Material.OAK_STAIRS);
        BlockData original = center.getBlockData().clone();

        BossPortalService.OpenResult result = service.open(List.of("central"));

        assertTrue(result.successful());
        assertEquals(Material.END_PORTAL, center.getType());
        assertTrue(service.containsActive(center.getLocation()));
        service.close();
        assertTrue(center.getBlockData().matches(original));
        assertFalse(service.active());
    }

    @Test
    void invalidFramePreventsOpening() {
        world.getBlockAt(9, 64, 8).setType(Material.AIR);

        BossPortalService.OpenResult result = service.open(List.of("central"));

        assertFalse(result.successful());
        assertFalse(service.active());
    }

    @Test
    void oneInvalidEnabledPortalMakesTheOpenResultFail() {
        BossPortalAnchor second = new BossPortalAnchor(
                "secondary", world.getName(), world.getUID(), 30, 64, 30);
        service.replaceConfigured(Map.of("central", anchor, "secondary", second));

        BossPortalService.OpenResult result = service.open(
                List.of("central", "secondary"));

        assertFalse(result.successful());
        assertEquals(List.of("central"), result.opened());
        assertFalse(result.failures().isEmpty());
        assertFalse(service.active());
    }

    private void buildFrameRing() {
        for (int offset = -1; offset <= 1; offset++) {
            world.getBlockAt(10 + offset, 64, 8)
                    .setType(Material.END_PORTAL_FRAME);
            world.getBlockAt(10 + offset, 64, 12)
                    .setType(Material.END_PORTAL_FRAME);
            world.getBlockAt(8, 64, 10 + offset)
                    .setType(Material.END_PORTAL_FRAME);
            world.getBlockAt(12, 64, 10 + offset)
                    .setType(Material.END_PORTAL_FRAME);
        }
    }
}
