package me.jadehypixel.annihilation.classes.impl.riftwalker;

import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@FunctionalInterface
interface RiftLandingResolver {
    Optional<Location> enemyLand(
            NexusSnapshot nexus,
            double distance,
            int horizontalSearch,
            int verticalSearch
    );

    static RiftLandingResolver paper() {
        return RiftLandingResolver::resolveEnemyLand;
    }

    static Location projectedEnemyLand(NexusSnapshot snapshot, double distance) {
        NexusSnapshot checked = Objects.requireNonNull(snapshot, "snapshot");
        Location nexus = checked.nexusLocation();
        Location base = checked.warpDestination();
        Vector direction = base.toVector().subtract(nexus.toVector()).setY(0.0D);
        if (direction.lengthSquared() <= 1.0E-9D) {
            throw new IllegalArgumentException("Base and Nexus need distinct horizontal positions");
        }
        direction.normalize().multiply(distance);
        Location result = nexus.clone().add(direction);
        result.setY(base.getY());
        result.setYaw(base.getYaw());
        result.setPitch(base.getPitch());
        return result;
    }

    private static Optional<Location> resolveEnemyLand(
            NexusSnapshot snapshot,
            double distance,
            int horizontalSearch,
            int verticalSearch
    ) {
        Location projected = snapshot.configuredRiftEnemyLanding().orElseGet(() -> {
            try {
                return projectedEnemyLand(snapshot, distance);
            } catch (IllegalArgumentException invalidMapData) {
                return null;
            }
        });
        if (projected == null) {
            return Optional.empty();
        }
        World world = projected.getWorld();
        if (world == null) {
            return Optional.empty();
        }
        int expectedY = projected.getBlockY();
        for (HorizontalOffset offset : horizontalOffsets(horizontalSearch)) {
            for (int yOffset : verticalOffsets(verticalSearch)) {
                int feetY = expectedY + yOffset;
                int x = projected.getBlockX() + offset.x();
                int z = projected.getBlockZ() + offset.z();
                if (isSafe(world, x, feetY, z)) {
                    return Optional.of(new Location(
                            world,
                            x + 0.5D,
                            feetY,
                            z + 0.5D,
                            projected.getYaw(),
                            projected.getPitch()));
                }
            }
        }
        return Optional.empty();
    }

    private static boolean isSafe(World world, int x, int feetY, int z) {
        if (feetY <= world.getMinHeight() || feetY + 1 >= world.getMaxHeight()) {
            return false;
        }
        Block floor = world.getBlockAt(x, feetY - 1, z);
        Block feet = world.getBlockAt(x, feetY, z);
        Block head = world.getBlockAt(x, feetY + 1, z);
        return floor.getType().isSolid()
                && !feet.getType().isSolid()
                && !head.getType().isSolid();
    }

    private static List<HorizontalOffset> horizontalOffsets(int radius) {
        List<HorizontalOffset> offsets = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                offsets.add(new HorizontalOffset(x, z));
            }
        }
        offsets.sort(Comparator
                .comparingInt(HorizontalOffset::distanceSquared)
                .thenComparingInt(HorizontalOffset::x)
                .thenComparingInt(HorizontalOffset::z));
        return offsets;
    }

    private static List<Integer> verticalOffsets(int radius) {
        List<Integer> offsets = new ArrayList<>();
        offsets.add(0);
        for (int distance = 1; distance <= radius; distance++) {
            offsets.add(distance);
            offsets.add(-distance);
        }
        return offsets;
    }

    record HorizontalOffset(int x, int z) {
        int distanceSquared() {
            return x * x + z * z;
        }
    }
}
