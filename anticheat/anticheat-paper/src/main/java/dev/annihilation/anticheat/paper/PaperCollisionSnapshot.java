package dev.annihilation.anticheat.paper;

import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.simulation.collision.CollisionAvailability;
import dev.annihilation.anticheat.simulation.collision.CollisionSnapshot;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.bukkit.World;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;

/** Main-thread, immutable, deliberately conservative collision view. */
final class PaperCollisionSnapshot implements CollisionSnapshot {
    private static final double EPSILON = 1.0E-7D;
    private final WorldKey world;
    private final long version;
    private final CollisionAvailability availability;
    private final Set<BlockCoordinate> fullBlocks;
    private final java.util.List<String> surroundingBlocks;

    private PaperCollisionSnapshot(WorldKey world, long version, CollisionAvailability availability,
                                   Set<BlockCoordinate> fullBlocks, java.util.List<String> surroundingBlocks) {
        this.world = world;
        this.version = version;
        this.availability = availability;
        this.fullBlocks = Set.copyOf(fullBlocks);
        this.surroundingBlocks = java.util.List.copyOf(surroundingBlocks);
    }

    static PaperCollisionSnapshot capture(World bukkitWorld, WorldPosition position, long tick,
                                          boolean includeDiagnostics) {
        Objects.requireNonNull(bukkitWorld, "bukkitWorld");
        Objects.requireNonNull(position, "position");
        WorldKey key = new WorldKey(bukkitWorld.getKey().toString());
        int centerX = floor(position.x());
        int centerY = floor(position.y());
        int centerZ = floor(position.z());
        Set<BlockCoordinate> full = new HashSet<>();
        java.util.List<String> surrounding = new java.util.ArrayList<>(150);
        CollisionAvailability availability = CollisionAvailability.AVAILABLE;

        for (int x = centerX - 2; x <= centerX + 2; x++) {
            for (int z = centerZ - 2; z <= centerZ + 2; z++) {
                if (!bukkitWorld.isChunkLoaded(x >> 4, z >> 4)) {
                    availability = CollisionAvailability.UNAVAILABLE;
                    continue;
                }
                for (int y = centerY - 2; y <= centerY + 3; y++) {
                    Block block = bukkitWorld.getBlockAt(x, y, z);
                    if (includeDiagnostics && !block.isEmpty() && surrounding.size() < 150) {
                        surrounding.add((x - centerX) + "," + (y - centerY) + "," + (z - centerZ)
                                + "=" + block.getType().getKey());
                    }
                    if (changesMovement(block.getType()) && availability != CollisionAvailability.UNAVAILABLE) {
                        availability = CollisionAvailability.PARTIAL;
                    }
                    if (block.isEmpty()) {
                        continue;
                    }
                    var boxes = block.getCollisionShape().getBoundingBoxes();
                    if (boxes.isEmpty()) {
                        continue;
                    }
                    if (boxes.size() == 1 && isUnitCube(boxes.iterator().next())) {
                        full.add(new BlockCoordinate(x, y, z));
                    } else if (availability != CollisionAvailability.UNAVAILABLE) {
                        availability = CollisionAvailability.PARTIAL;
                    }
                }
            }
        }
        return new PaperCollisionSnapshot(key, tick, availability, full, surrounding);
    }

    private static boolean isUnitCube(BoundingBox box) {
        return close(box.getMinX(), 0.0D) && close(box.getMinY(), 0.0D) && close(box.getMinZ(), 0.0D)
                && close(box.getMaxX(), 1.0D) && close(box.getMaxY(), 1.0D) && close(box.getMaxZ(), 1.0D);
    }

    private static boolean close(double value, double expected) {
        return Math.abs(value - expected) <= EPSILON;
    }

    private static boolean changesMovement(Material material) {
        return switch (material) {
            case ICE, PACKED_ICE, BLUE_ICE, FROSTED_ICE, SLIME_BLOCK, HONEY_BLOCK,
                    SOUL_SAND, SOUL_SOIL, COBWEB, SCAFFOLDING, WATER, LAVA,
                    BUBBLE_COLUMN, POWDER_SNOW, LADDER, VINE, WEEPING_VINES,
                    WEEPING_VINES_PLANT, TWISTING_VINES, TWISTING_VINES_PLANT -> true;
            default -> false;
        };
    }

    private static int floor(double value) {
        int integer = (int) value;
        return value < integer ? integer - 1 : integer;
    }

    @Override
    public WorldKey world() {
        return world;
    }

    @Override
    public long version() {
        return version;
    }

    @Override
    public CollisionAvailability availability() {
        return availability;
    }

    @Override
    public boolean isFullBlock(int x, int y, int z) {
        return fullBlocks.contains(new BlockCoordinate(x, y, z));
    }

    String snapshotId() {
        return world.value() + "@tick-" + version;
    }

    java.util.List<String> surroundingBlocks() {
        return surroundingBlocks;
    }

    private record BlockCoordinate(int x, int y, int z) {
    }
}
