package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Disk codec used by isolated map workshops and published operator maps. */
public final class GameMapYamlCodec {
    private GameMapYamlCodec() {
    }

    public static GameMapDefinition load(Path path) throws IOException {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(
                Objects.requireNonNull(path, "path").toFile());
        return decode(yaml);
    }

    public static GameMapDefinition decode(YamlConfiguration yaml) {
        YamlConfiguration checked = Objects.requireNonNull(yaml, "yaml");
        MapPoint center = point(checked, "center");
        int minimumX = integer(checked, "bounds.minimum.x");
        int maximumX = integer(checked, "bounds.maximum.x");
        int minimumZ = integer(checked, "bounds.minimum.z");
        int maximumZ = integer(checked, "bounds.maximum.z");
        return new GameMapDefinition(
                text(checked, "id"),
                text(checked, "display-name"),
                text(checked, "world.name"),
                center,
                List.of(MapRegion.verticalColumn(
                        minimumX, maximumX, minimumZ, maximumZ)),
                protectedRegions(checked),
                integer(checked, "maximum-build-y"),
                teams(checked),
                List.of());
    }

    private static List<MapRegion> protectedRegions(YamlConfiguration yaml) {
        ConfigurationSection section = yaml.getConfigurationSection("protected-regions");
        if (section == null || section.getKeys(false).isEmpty()) {
            return List.of();
        }
        List<MapRegion> regions = new ArrayList<>();
        for (String id : section.getKeys(false)) {
            String prefix = "protected-regions." + id + ".";
            regions.add(new MapRegion(
                    integer(yaml, prefix + "minimum.x"),
                    integer(yaml, prefix + "maximum.x"),
                    integer(yaml, prefix + "minimum.y"),
                    integer(yaml, prefix + "maximum.y"),
                    integer(yaml, prefix + "minimum.z"),
                    integer(yaml, prefix + "maximum.z")));
        }
        return regions;
    }

    private static List<TeamMapDefinition> teams(YamlConfiguration yaml) {
        ConfigurationSection section = yaml.getConfigurationSection("teams");
        if (section == null || section.getKeys(false).isEmpty()) {
            throw new IllegalArgumentException("Map teams must be a non-empty section");
        }
        List<TeamMapDefinition> teams = new ArrayList<>();
        for (String id : section.getKeys(false)) {
            TeamId team;
            try {
                team = TeamId.valueOf(id.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("Unknown map team " + id, exception);
            }
            String prefix = "teams." + id + ".";
            String protection = prefix + "protection.";
            List<MapPoint> spawns = new ArrayList<>();
            spawns.add(point(yaml, prefix + "spawn"));
            spawns.addAll(points(yaml, prefix + "additional-spawns"));
            if (spawns.size() > 4) {
                throw new IllegalArgumentException(
                        prefix + "additional-spawns may contain at most three points");
            }
            teams.add(new TeamMapDefinition(
                    team,
                    spawns,
                    point(yaml, prefix + "defender-spawn"),
                    point(yaml, prefix + "rift-enemy-landing"),
                    blockPoint(yaml, prefix + "nexus"),
                    List.of(new MapRegion(
                            integer(yaml, protection + "minimum.x"),
                            integer(yaml, protection + "maximum.x"),
                            integer(yaml, protection + "minimum.y"),
                            integer(yaml, protection + "maximum.y"),
                            integer(yaml, protection + "minimum.z"),
                            integer(yaml, protection + "maximum.z")))));
        }
        return teams;
    }

    private static List<MapPoint> points(
            YamlConfiguration yaml,
            String path
    ) {
        Object value = yaml.get(path);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> configured)) {
            throw new IllegalArgumentException(
                    "Expected map point list " + path);
        }
        List<MapPoint> points = new ArrayList<>();
        for (int index = 0; index < configured.size(); index++) {
            Object entry = configured.get(index);
            if (!(entry instanceof Map<?, ?> values)) {
                throw new IllegalArgumentException(
                        "Expected map point " + path + "[" + index + "]");
            }
            points.add(new MapPoint(
                    decimal(values, "x", path, index),
                    decimal(values, "y", path, index),
                    decimal(values, "z", path, index)));
        }
        return points;
    }

    private static double decimal(
            Map<?, ?> values,
            String key,
            String path,
            int index
    ) {
        Object value = values.get(key);
        if (!(value instanceof Number number)
                || !Double.isFinite(number.doubleValue())) {
            throw new IllegalArgumentException(
                    "Expected finite map value "
                            + path + "[" + index + "]." + key);
        }
        return number.doubleValue();
    }

    private static MapPoint point(YamlConfiguration yaml, String path) {
        return new MapPoint(
                decimal(yaml, path + ".x"),
                decimal(yaml, path + ".y"),
                decimal(yaml, path + ".z"));
    }

    private static MapBlockPosition blockPoint(
            YamlConfiguration yaml,
            String path
    ) {
        return new MapBlockPosition(
                integer(yaml, path + ".x"),
                integer(yaml, path + ".y"),
                integer(yaml, path + ".z"));
    }

    private static String text(YamlConfiguration yaml, String path) {
        String value = yaml.getString(path);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing text map value " + path);
        }
        return value;
    }

    private static int integer(YamlConfiguration yaml, String path) {
        Object value = yaml.get(path);
        if (!(value instanceof Number number)
                || !Double.isFinite(number.doubleValue())
                || Double.compare(number.doubleValue(), number.intValue()) != 0) {
            throw new IllegalArgumentException(
                    "Expected integer map value " + path);
        }
        return number.intValue();
    }

    private static double decimal(YamlConfiguration yaml, String path) {
        Object value = yaml.get(path);
        if (!(value instanceof Number number)
                || !Double.isFinite(number.doubleValue())) {
            throw new IllegalArgumentException(
                    "Expected finite map value " + path);
        }
        return number.doubleValue();
    }
}
