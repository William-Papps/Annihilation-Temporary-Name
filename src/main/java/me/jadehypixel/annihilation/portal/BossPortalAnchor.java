package me.jadehypixel.annihilation.portal;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** Exact center of one horizontal 3x3 boss entry portal. */
public record BossPortalAnchor(
        String id,
        String worldName,
        UUID recordedWorldId,
        int x,
        int y,
        int z
) {
    public BossPortalAnchor {
        id = Objects.requireNonNull(id, "id").trim().toLowerCase(Locale.ROOT);
        if (!id.matches("[a-z0-9_-]+")) {
            throw new IllegalArgumentException("Portal ID must use letters, digits, _ or -");
        }
        worldName = Objects.requireNonNull(worldName, "worldName").trim();
        if (worldName.isEmpty()) {
            throw new IllegalArgumentException("Portal world cannot be blank");
        }
        Objects.requireNonNull(recordedWorldId, "recordedWorldId");
    }

    public BlockBox interior() {
        return new BlockBox(worldName, x - 1, x + 1, y, y, z - 1, z + 1);
    }

    public Location center(World world) {
        if (!Objects.requireNonNull(world, "world").getName().equals(worldName)) {
            throw new IllegalArgumentException("Wrong world for portal " + id);
        }
        return new Location(world, x, y, z);
    }
}
