package me.jadehypixel.annihilation.classes.impl.dasher;

import me.jadehypixel.annihilation.region.RegionService;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DasherDestinationResolverTest {
    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;
    private AtomicReference<Block> selected;
    private AtomicBoolean insideMap;
    private AtomicBoolean protectedDestination;
    private DasherDestinationResolver resolver;
    private DasherSettings settings;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        player = server.addPlayer("Dasher");
        player.teleport(new Location(world, 0.5D, 64.0D, 0.5D, 43.0F, -17.0F));
        selected = new AtomicReference<>();
        insideMap = new AtomicBoolean(true);
        protectedDestination = new AtomicBoolean(false);
        resolver = DasherDestinationResolver.withHitBlocks(
                (ignored, range) -> Optional.ofNullable(selected.get()));
        settings = new DasherSettings(5.0D, 20.0D, 10.0D, 15.0D, 1.0D, 2);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void buildsCenteredSafeLandingAndPreservesView() {
        selectSupport(0, 63, 8, Material.STONE);

        DasherDestination destination = resolver.resolve(player, settings, regions()).orElseThrow();

        assertEquals(8.0D, destination.distance(), 1.0E-9D);
        assertEquals(0.5D, destination.landing().getX(), 1.0E-9D);
        assertEquals(64.0D, destination.landing().getY(), 1.0E-9D);
        assertEquals(8.5D, destination.landing().getZ(), 1.0E-9D);
        assertEquals(43.0F, destination.landing().getYaw(), 1.0E-6F);
        assertEquals(-17.0F, destination.landing().getPitch(), 1.0E-6F);
        assertEquals(new Location(world, 0.0D, 63.0D, 8.0D), destination.previewBlock());
    }

    @Test
    void rejectsPassableForbiddenObstructedProtectedAndOutsideLandings() {
        selectSupport(0, 63, 8, Material.TALL_GRASS);
        assertFalse(resolve().isPresent());

        selectSupport(0, 63, 8, Material.GLASS);
        assertFalse(resolve().isPresent());

        selectSupport(0, 63, 8, Material.STONE);
        world.getBlockAt(0, 64, 8).setType(Material.STONE);
        assertFalse(resolve().isPresent());
        world.getBlockAt(0, 64, 8).setType(Material.AIR);
        world.getBlockAt(0, 65, 8).setType(Material.STONE);
        assertFalse(resolve().isPresent());
        world.getBlockAt(0, 65, 8).setType(Material.AIR);

        protectedDestination.set(true);
        assertFalse(resolve().isPresent());
        protectedDestination.set(false);
        insideMap.set(false);
        assertFalse(resolve().isPresent());
    }

    @Test
    void rejectsTargetsWhoseActualLandingDistanceIsOutsideRange() {
        selectSupport(0, 63, 4, Material.STONE);
        assertFalse(resolve().isPresent());

        selectSupport(0, 63, 21, Material.STONE);
        assertFalse(resolve().isPresent());
    }

    @Test
    void allowsWaterInTheLandingColumnBecauseBlinkCanTravelThroughWater() {
        selectSupport(0, 62, 8, Material.STONE);
        world.getBlockAt(0, 63, 8).setType(Material.WATER);
        world.getBlockAt(0, 64, 8).setType(Material.WATER);

        assertTrue(resolve().isPresent());
    }

    private Optional<DasherDestination> resolve() {
        return resolver.resolve(player, settings, regions());
    }

    private void selectSupport(int x, int y, int z, Material material) {
        Block block = world.getBlockAt(x, y, z);
        block.setType(material);
        selected.set(block);
    }

    private RegionService regions() {
        return new RegionService() {
            @Override
            public boolean isInsidePlayableMap(Location location) {
                return insideMap.get();
            }

            @Override
            public boolean isProtectedFor(java.util.UUID playerId, Location location) {
                return protectedDestination.get();
            }
        };
    }
}
