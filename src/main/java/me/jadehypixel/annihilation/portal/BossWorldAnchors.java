package me.jadehypixel.annihilation.portal;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.Objects;
import java.util.Optional;

/** Optional map-authored boss-world positions. Completeness is validated at match start. */
public record BossWorldAnchors(
        String worldName,
        Optional<Position> bossSpawn,
        Optional<Position> playerSpawn,
        Optional<Position> spectatorSpawn,
        Optional<Position> arenaMinimum,
        Optional<Position> arenaMaximum
) {
    public BossWorldAnchors {
        worldName = Objects.requireNonNull(worldName, "worldName").trim();
        bossSpawn = Objects.requireNonNull(bossSpawn, "bossSpawn");
        playerSpawn = Objects.requireNonNull(playerSpawn, "playerSpawn");
        spectatorSpawn = Objects.requireNonNull(spectatorSpawn, "spectatorSpawn");
        arenaMinimum = Objects.requireNonNull(arenaMinimum, "arenaMinimum");
        arenaMaximum = Objects.requireNonNull(arenaMaximum, "arenaMaximum");
    }

    public boolean complete() {
        return !worldName.isBlank()
                && bossSpawn.isPresent()
                && playerSpawn.isPresent()
                && arenaMinimum.isPresent()
                && arenaMaximum.isPresent();
    }

    public record Position(double x, double y, double z, float yaw, float pitch) {
        public Position {
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                    || !Float.isFinite(yaw) || !Float.isFinite(pitch)) {
                throw new IllegalArgumentException(
                        "Boss-world position coordinates must be finite");
            }
        }

        public Location location(World world) {
            return new Location(world, x, y, z, yaw, pitch);
        }
    }
}
