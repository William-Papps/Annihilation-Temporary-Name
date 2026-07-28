package me.jadehypixel.annihilation.boss;

import me.jadehypixel.annihilation.map.WorldTemplateInstaller;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.plugin.Plugin;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/** Operator helper and runtime loader for the isolated boss arena world. */
public final class BossArenaWorldService {
    public BossArenaWorldService(Plugin plugin) {
        Objects.requireNonNull(plugin, "plugin");
    }

    public World createOrLoad(String worldName) {
        String checkedName = WorldTemplateInstaller.validateWorldName(worldName);
        World loaded = Bukkit.getWorld(checkedName);
        if (loaded != null) {
            configure(loaded);
            return loaded;
        }
        Path folder = worldFolder(checkedName);
        boolean newWorld = !Files.isRegularFile(folder.resolve("level.dat"));
        World created = Bukkit.createWorld(creator(checkedName));
        if (created == null) {
            throw new IllegalStateException(
                    "Could not create or load boss world " + checkedName);
        }
        configure(created);
        if (newWorld) {
            createStarterPlatform(created);
        }
        return created;
    }

    public Optional<World> loadIfPresent(String worldName) {
        String checkedName = WorldTemplateInstaller.validateWorldName(worldName);
        World loaded = Bukkit.getWorld(checkedName);
        if (loaded != null) {
            configure(loaded);
            return Optional.of(loaded);
        }
        if (!exists(checkedName)) {
            return Optional.empty();
        }
        return Optional.ofNullable(Bukkit.createWorld(creator(checkedName)));
    }

    public boolean exists(String worldName) {
        String checkedName = WorldTemplateInstaller.validateWorldName(worldName);
        return Files.isRegularFile(worldFolder(checkedName).resolve("level.dat"));
    }

    public Location defaultEntry(World world) {
        return new Location(Objects.requireNonNull(world, "world"),
                0.5D, 64.0D, 0.5D);
    }

    private WorldCreator creator(String worldName) {
        return new WorldCreator(worldName)
                .generator(new BossArenaChunkGenerator())
                .generateStructures(false);
    }

    private Path worldFolder(String worldName) {
        Path container = Bukkit.getWorldContainer().toPath()
                .toAbsolutePath()
                .normalize();
        Path folder = container.resolve(worldName).normalize();
        if (!folder.startsWith(container)) {
            throw new IllegalArgumentException("Boss world path escapes the world container");
        }
        return folder;
    }

    private static void configure(World world) {
        world.setAutoSave(true);
        world.setStorm(false);
        world.setThundering(false);
        world.setTime(6000L);
    }

    private static void createStarterPlatform(World world) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                world.getBlockAt(x, 63, z).setType(Material.STONE, false);
            }
        }
        world.setSpawnLocation(0, 64, 0);
    }
}
