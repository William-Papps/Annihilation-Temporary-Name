package me.jadehypixel.annihilation.game.rejoin;

import me.jadehypixel.annihilation.map.GameMapDefinition;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.Objects;
import java.util.function.Predicate;

/** Validates a saved arena stand location and otherwise selects team spawn. */
public final class RejoinLocationResolver {
    private final Predicate<Location> standSafety;

    public RejoinLocationResolver() {
        this(RejoinLocationResolver::safeStand);
    }

    RejoinLocationResolver(Predicate<Location> standSafety) {
        this.standSafety = Objects.requireNonNull(
                standSafety, "standSafety");
    }

    public Resolution resolve(
            GameMapDefinition map,
            World world,
            PlayerStateSnapshot.SavedLocation saved,
            Location fallback
    ) {
        GameMapDefinition checkedMap = Objects.requireNonNull(map, "map");
        World checkedWorld = Objects.requireNonNull(world, "world");
        PlayerStateSnapshot.SavedLocation checkedSaved =
                Objects.requireNonNull(saved, "saved");
        Location checkedFallback = Objects.requireNonNull(
                fallback, "fallback").clone();
        if (checkedFallback.getWorld() == null
                || !checkedWorld.equals(checkedFallback.getWorld())) {
            throw new IllegalArgumentException(
                    "Fallback must belong to the active match world");
        }

        if (checkedSaved.worldId().equals(checkedMap.worldName())
                && checkedSaved.worldId().equals(checkedWorld.getName())) {
            Location candidate = new Location(
                    checkedWorld,
                    checkedSaved.x(),
                    checkedSaved.y(),
                    checkedSaved.z(),
                    checkedSaved.yaw(),
                    checkedSaved.pitch());
            if (checkedMap.containsPlayable(
                    candidate.getBlockX(),
                    candidate.getBlockY(),
                    candidate.getBlockZ())
                    && standSafety.test(candidate)) {
                return new Resolution(candidate, false);
            }
        }
        return new Resolution(checkedFallback, true);
    }

    private static boolean safeStand(Location location) {
        World world = location.getWorld();
        if (world == null
                || location.getY() < world.getMinHeight() + 1.0D
                || location.getY() >= world.getMaxHeight() - 1.0D) {
            return false;
        }
        Block feet = location.getBlock();
        Block head = feet.getRelative(0, 1, 0);
        Block floor = feet.getRelative(0, -1, 0);
        return feet.isPassable()
                && head.isPassable()
                && floor.getType().isSolid();
    }

    public record Resolution(Location location, boolean usedFallback) {
        public Resolution {
            location = Objects.requireNonNull(
                    location, "location").clone();
        }

        @Override
        public Location location() {
            return location.clone();
        }
    }
}
