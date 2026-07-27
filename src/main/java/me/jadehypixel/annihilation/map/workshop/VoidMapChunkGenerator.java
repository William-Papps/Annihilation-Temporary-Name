package me.jadehypixel.annihilation.map.workshop;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.jetbrains.annotations.NotNull;

import java.util.Random;

/** Thread-safe all-air generator used by every editable workshop world. */
final class VoidMapChunkGenerator extends ChunkGenerator {
    @Override
    public int getBaseHeight(
            @NotNull WorldInfo worldInfo,
            @NotNull Random random,
            int x,
            int z,
            @NotNull HeightMap heightMap
    ) {
        return worldInfo.getMinHeight();
    }

    @Override
    public Location getFixedSpawnLocation(
            @NotNull World world,
            @NotNull Random random
    ) {
        return new Location(world, 0.5D, 64.0D, 0.5D);
    }
}
