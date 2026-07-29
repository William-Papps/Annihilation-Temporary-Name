package me.jadehypixel.annihilation.map;

import org.bukkit.World;

import java.util.Objects;
import java.util.UUID;

/** Exact mutable environment baseline for one disposable instance world. */
public record GameWorldStateSnapshot(
        UUID worldId,
        String worldName,
        boolean storm,
        boolean thundering,
        long time,
        int weatherDuration,
        int thunderDuration,
        int clearWeatherDuration
) {
    public GameWorldStateSnapshot {
        Objects.requireNonNull(worldId, "worldId");
        worldName = Objects.requireNonNull(
                worldName, "worldName");
    }

    public static GameWorldStateSnapshot capture(World world) {
        World checked = Objects.requireNonNull(world, "world");
        return new GameWorldStateSnapshot(
                checked.getUID(),
                checked.getName(),
                checked.hasStorm(),
                checked.isThundering(),
                checked.getTime(),
                checked.getWeatherDuration(),
                checked.getThunderDuration(),
                checked.getClearWeatherDuration());
    }

    public void restore(World world) {
        World checked = Objects.requireNonNull(world, "world");
        if (!worldId.equals(checked.getUID())
                || !worldName.equals(checked.getName())) {
            throw new IllegalArgumentException(
                    "World baseline belongs to another world");
        }
        checked.setStorm(storm);
        checked.setThundering(thundering);
        checked.setTime(time);
        checked.setWeatherDuration(weatherDuration);
        checked.setThunderDuration(thunderDuration);
        checked.setClearWeatherDuration(clearWeatherDuration);
    }
}
