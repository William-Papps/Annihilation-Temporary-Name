package me.jadehypixel.annihilation.map;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;

/** Installs, loads, and validates the configured immutable arena template. */
public final class GameMapBootstrap {
    private GameMapBootstrap() {
    }

    public static Result load(
            JavaPlugin plugin,
            GameMapDefinition definition,
            String templateResource
    ) {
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
            MapTemplateRepository templates = new MapTemplateRepository(checkedPlugin);
            boolean external = templates.isExternal(checkedTemplate);
            if (external && java.nio.file.Files.exists(worldFolder)) {
                try {
                    WorldTemplateInstaller.deleteInstalledWorld(container, checkedName);
                } catch (IOException error) {
                    throw new IllegalStateException(
                            "Could not reset published arena '"
                                    + checkedDefinition.displayName() + "'",
                            error);
                }
            }
            if (!java.nio.file.Files.exists(worldFolder)) {
                try (MapTemplateRepository.TemplateSource template =
                        templates.open(checkedTemplate)) {
                    installResult = WorldTemplateInstaller.install(
                            template.input(), container, checkedName);
                } catch (IOException error) {
                    throw new IllegalStateException(
                            "Could not install arena '" + checkedDefinition.displayName() + "'", error);
                }
            }
            loaded = checkedPlugin.getServer().createWorld(
                    new WorldCreator(checkedName).generateStructures(false));
        }
        if (loaded == null) {
            throw new IllegalStateException("Could not load arena world '" + checkedName + "'");
        }
        validate(loaded, checkedDefinition);
        return new Result(loaded, installResult);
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
            for (int index = 0; index < team.spawns().size(); index++) {
                MapPoint spawn = team.spawns().get(index);
                requireSolid(
                        checked,
                        (int) Math.floor(spawn.x()),
                        (int) Math.floor(spawn.y()) - 1,
                        (int) Math.floor(spawn.z()),
                        team.team() + " spawn " + (index + 1) + " floor");
            }
            MapBlockPosition nexus = team.nexus();
            requireMaterial(
                    checked,
                    nexus.x(),
                    nexus.y(),
                    nexus.z(),
                    Material.END_STONE,
                    team.team() + " Nexus");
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

    private static void requireMaterial(
            World world,
            int x,
            int y,
            int z,
            Material expected,
            String anchor
    ) {
        Material actual = world.getBlockAt(x, y, z).getType();
        if (actual != expected) {
            throw new IllegalStateException(anchor + " must be " + expected + " at "
                    + x + "," + y + "," + z + " in world '" + world.getName()
                    + "' but found " + actual);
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
