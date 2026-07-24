package me.jadehypixel.annihilation.map;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Objects;

/** Installs, loads, and validates the bundled Coastal arena before matches can begin. */
public final class CoastalMapBootstrap {
    public static final String TEMPLATE_RESOURCE = "maps/coastal.zip";

    private CoastalMapBootstrap() {
    }

    public static Result load(JavaPlugin plugin, String worldName) {
        return load(plugin, CoastalMapDefinition.create(worldName));
    }

    public static Result load(JavaPlugin plugin, GameMapDefinition definition) {
        return load(plugin, definition, TEMPLATE_RESOURCE);
    }

    public static Result load(JavaPlugin plugin, GameMapDefinition definition, String templateResource) {
        JavaPlugin checkedPlugin = Objects.requireNonNull(plugin, "plugin");
        GameMapDefinition checkedDefinition = Objects.requireNonNull(definition, "definition");
        String checkedTemplate = Objects.requireNonNull(templateResource, "templateResource");
        String checkedName = checkedDefinition.worldName();
        World loaded = checkedPlugin.getServer().getWorld(checkedName);
        WorldTemplateInstaller.InstallResult installResult =
                WorldTemplateInstaller.InstallResult.ALREADY_PRESENT;
        if (loaded == null) {
            Path container = checkedPlugin.getServer().getWorldContainer().toPath();
            Path worldFolder = container.resolve(checkedName);
            if (!java.nio.file.Files.exists(worldFolder)) {
                try (InputStream template = checkedPlugin.getResource(checkedTemplate)) {
                    if (template == null) {
                        throw new IllegalStateException(
                                "Bundled map template is missing: " + checkedTemplate);
                    }
                    installResult = WorldTemplateInstaller.install(
                            template, container, checkedName);
                } catch (IOException error) {
                    throw new IllegalStateException(
                            "Could not install the bundled Coastal arena", error);
                }
            }
            loaded = checkedPlugin.getServer().createWorld(
                    new WorldCreator(checkedName).generateStructures(false));
        }
        if (loaded == null) {
            throw new IllegalStateException("Could not load Coastal arena world '" + checkedName + "'");
        }
        validate(loaded, checkedDefinition);
        return new Result(loaded, installResult);
    }

    public static void validate(World world) {
        validate(world, CoastalMapDefinition.create(world.getName()));
    }

    public static void validate(World world, GameMapDefinition definition) {
        World checked = Objects.requireNonNull(world, "world");
        GameMapDefinition checkedDefinition = Objects.requireNonNull(definition, "definition");
        if (!checked.getName().equals(checkedDefinition.worldName())) {
            throw new IllegalArgumentException("Map definition world '"
                    + checkedDefinition.worldName() + "' does not match loaded world '"
                    + checked.getName() + "'");
        }
        for (TeamMapDefinition team : checkedDefinition.teams().values()) {
            MapPoint spawn = team.spawn();
            requireSolid(
                    checked,
                    (int) Math.floor(spawn.x()),
                    (int) Math.floor(spawn.y()) - 1,
                    (int) Math.floor(spawn.z()),
                    team.team() + " spawn floor");
            MapBlockPosition nexus = team.nexus();
            requireSolid(
                    checked,
                    nexus.x(),
                    nexus.y() - 1,
                    nexus.z(),
                    team.team() + " Nexus structure");
        }
    }

    private static void requireSolid(World world, int x, int y, int z, String anchor) {
        Material material = world.getBlockAt(x, y, z).getType();
        if (material.isAir() || !material.isSolid()) {
            throw new IllegalStateException(anchor + " is missing at "
                    + x + "," + y + "," + z + " in world '" + world.getName() + "'");
        }
    }

    public record Result(
            World world,
            WorldTemplateInstaller.InstallResult installResult
    ) {
        public Result {
            Objects.requireNonNull(world, "world");
            Objects.requireNonNull(installResult, "installResult");
        }
    }
}
