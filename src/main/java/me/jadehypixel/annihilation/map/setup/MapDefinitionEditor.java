package me.jadehypixel.annihilation.map.setup;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Bounded, atomic persistence for operator-authored map anchors.
 */
public final class MapDefinitionEditor {
    private static final int MAX_BACKUPS_PER_MAP = 10;
    private final Path dataDirectory;
    private final Clock clock;

    public MapDefinitionEditor(Path dataDirectory) {
        this(dataDirectory, Clock.systemUTC());
    }

    MapDefinitionEditor(Path dataDirectory, Clock clock) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory")
                .toAbsolutePath()
                .normalize();
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public EditResult write(
            String relativeMapFile,
            String mapId,
            TeamId team,
            MapAnchorType type,
            Location location
    ) throws IOException, InvalidConfigurationException {
        return write(relativeMapFile, mapId, team, type, 1, location);
    }

    public EditResult write(
            String relativeMapFile,
            String mapId,
            TeamId team,
            MapAnchorType type,
            int spawnSlot,
            Location location
    ) throws IOException, InvalidConfigurationException {
        Objects.requireNonNull(team, "team");
        Objects.requireNonNull(type, "type");
        if (spawnSlot < 1 || spawnSlot > 4) {
            throw new IllegalArgumentException("Spawn slot must be from 1 to 4");
        }
        if (type != MapAnchorType.SPAWN && spawnSlot != 1) {
            throw new IllegalArgumentException(
                    "Only ordinary team spawns have numbered slots");
        }
        Location checked = Objects.requireNonNull(location, "location");
        if (checked.getWorld() == null) {
            throw new IllegalArgumentException("Map anchor has no world");
        }

        Path target = resolve(relativeMapFile);
        byte[] previous = Files.readAllBytes(target);
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(new String(previous, StandardCharsets.UTF_8));
        String expectedId = yaml.getString("id");
        if (!Objects.equals(mapId, expectedId)) {
            throw new IllegalArgumentException(
                    "Map file ID '" + expectedId + "' does not match active map '" + mapId + "'");
        }
        String expectedWorld = yaml.getString("world.name");
        if (!checked.getWorld().getName().equals(expectedWorld)) {
            throw new IllegalArgumentException(
                    "Stand in active map world '" + expectedWorld + "' to edit its anchors");
        }

        String path = "teams."
                + team.name().toLowerCase(Locale.ROOT)
                + "."
                + type.yamlKey();
        String teamPath = "teams."
                + team.name().toLowerCase(Locale.ROOT);
        if (!yaml.isConfigurationSection(teamPath)) {
            throw new IllegalArgumentException(
                    "The active map does not configure team "
                            + team.name().toLowerCase(Locale.ROOT));
        }
        if (type == MapAnchorType.NEXUS) {
            translateProtectionWithNexus(
                    yaml, teamPath, checked.getBlockX(), checked.getBlockZ());
        }
        if (type == MapAnchorType.SPAWN && spawnSlot > 1) {
            writeAdditionalSpawn(yaml, teamPath, spawnSlot, checked);
        } else {
            yaml.set(path, locationValues(checked, type == MapAnchorType.NEXUS));
        }

        Path backup = createBackup(target, mapId, previous);
        writeAtomically(target, yaml.saveToString().getBytes(StandardCharsets.UTF_8));
        pruneBackups(mapId);
        return new EditResult(target, backup, previous);
    }

    public EditResult writeProtectedRegion(
            String relativeMapFile,
            String mapId,
            String regionId,
            Location first,
            Location second
    ) throws IOException, InvalidConfigurationException {
        Location checkedFirst = Objects.requireNonNull(first, "first");
        Location checkedSecond = Objects.requireNonNull(second, "second");
        World firstWorld = checkedFirst.getWorld();
        World secondWorld = checkedSecond.getWorld();
        if (firstWorld == null || secondWorld == null
                || !firstWorld.getName().equals(secondWorld.getName())) {
            throw new IllegalArgumentException(
                    "Protected-region positions must be in the same world");
        }
        String id = protectedRegionId(regionId);
        YamlConfiguration yaml = readMap(relativeMapFile, mapId, firstWorld.getName());
        String path = "protected-regions." + id;
        yaml.set(path + ".minimum.x", Math.min(
                checkedFirst.getBlockX(), checkedSecond.getBlockX()));
        yaml.set(path + ".maximum.x", Math.max(
                checkedFirst.getBlockX(), checkedSecond.getBlockX()));
        yaml.set(path + ".minimum.y", Math.min(
                checkedFirst.getBlockY(), checkedSecond.getBlockY()));
        yaml.set(path + ".maximum.y", Math.max(
                checkedFirst.getBlockY(), checkedSecond.getBlockY()));
        yaml.set(path + ".minimum.z", Math.min(
                checkedFirst.getBlockZ(), checkedSecond.getBlockZ()));
        yaml.set(path + ".maximum.z", Math.max(
                checkedFirst.getBlockZ(), checkedSecond.getBlockZ()));
        return saveLoaded(relativeMapFile, mapId, yaml);
    }

    public EditResult removeProtectedRegion(
            String relativeMapFile,
            String mapId,
            String regionId
    ) throws IOException, InvalidConfigurationException {
        String id = protectedRegionId(regionId);
        Path target = resolve(relativeMapFile);
        byte[] previous = Files.readAllBytes(target);
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(new String(previous, StandardCharsets.UTF_8));
        validateMapId(yaml, mapId);
        String path = "protected-regions." + id;
        if (!yaml.isConfigurationSection(path)) {
            throw new IllegalArgumentException("Unknown protected region: " + id);
        }
        yaml.set(path, null);
        if (yaml.isConfigurationSection("protected-regions")
                && yaml.getConfigurationSection("protected-regions")
                .getKeys(false)
                .isEmpty()) {
            yaml.set("protected-regions", null);
        }
        return saveLoaded(target, mapId, previous, yaml);
    }

    private static void writeAdditionalSpawn(
            YamlConfiguration yaml,
            String teamPath,
            int spawnSlot,
            Location location
    ) {
        Map<String, Object> primary = pointValues(
                yaml, teamPath + ".spawn");
        List<Map<String, Object>> additional = new java.util.ArrayList<>();
        Object configured = yaml.get(teamPath + ".additional-spawns");
        if (configured != null) {
            if (!(configured instanceof List<?> values)) {
                throw new IllegalArgumentException(
                        teamPath + ".additional-spawns must be a list");
            }
            for (Object value : values) {
                if (!(value instanceof Map<?, ?> point)) {
                    throw new IllegalArgumentException(
                            teamPath + ".additional-spawns entries must be points");
                }
                Map<String, Object> copy = new LinkedHashMap<>();
                point.forEach((key, coordinate) ->
                        copy.put(String.valueOf(key), coordinate));
                additional.add(copy);
            }
        }
        if (additional.size() > 3) {
            throw new IllegalArgumentException(
                    teamPath + ".additional-spawns may contain at most three points");
        }
        while (additional.size() < 3) {
            additional.add(new LinkedHashMap<>(primary));
        }
        additional.set(spawnSlot - 2, locationValues(location, false));
        yaml.set(teamPath + ".additional-spawns", additional);
    }

    private YamlConfiguration readMap(
            String relativeMapFile,
            String mapId,
            String expectedWorld
    ) throws IOException, InvalidConfigurationException {
        Path target = resolve(relativeMapFile);
        byte[] previous = Files.readAllBytes(target);
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(new String(previous, StandardCharsets.UTF_8));
        validateMapId(yaml, mapId);
        String configuredWorld = yaml.getString("world.name");
        if (!Objects.equals(configuredWorld, expectedWorld)) {
            throw new IllegalArgumentException(
                    "Stand in map world '" + configuredWorld + "' to edit its protection boxes");
        }
        return yaml;
    }

    private EditResult saveLoaded(
            String relativeMapFile,
            String mapId,
            YamlConfiguration yaml
    ) throws IOException {
        Path target = resolve(relativeMapFile);
        byte[] previous = Files.readAllBytes(target);
        return saveLoaded(target, mapId, previous, yaml);
    }

    private EditResult saveLoaded(
            Path target,
            String mapId,
            byte[] previous,
            YamlConfiguration yaml
    ) throws IOException {
        Path backup = createBackup(target, mapId, previous);
        writeAtomically(target, yaml.saveToString().getBytes(StandardCharsets.UTF_8));
        pruneBackups(mapId);
        return new EditResult(target, backup, previous);
    }

    private static void validateMapId(YamlConfiguration yaml, String mapId) {
        String expectedId = yaml.getString("id");
        if (!Objects.equals(mapId, expectedId)) {
            throw new IllegalArgumentException(
                    "Map file ID '" + expectedId + "' does not match active map '" + mapId + "'");
        }
    }

    private static Map<String, Object> pointValues(
            YamlConfiguration yaml,
            String path
    ) {
        Map<String, Object> point = new LinkedHashMap<>();
        for (String coordinate : List.of("x", "y", "z")) {
            Object value = yaml.get(path + "." + coordinate);
            if (!(value instanceof Number number)
                    || !Double.isFinite(number.doubleValue())) {
                throw new IllegalArgumentException(
                        path + "." + coordinate + " must be a finite number");
            }
            point.put(coordinate, number.doubleValue());
        }
        return point;
    }

    private static Map<String, Object> locationValues(
            Location location,
            boolean blockCoordinates
    ) {
        Map<String, Object> point = new LinkedHashMap<>();
        point.put("x", blockCoordinates
                ? location.getBlockX() : location.getX());
        point.put("y", blockCoordinates
                ? location.getBlockY() : location.getY());
        point.put("z", blockCoordinates
                ? location.getBlockZ() : location.getZ());
        return point;
    }

    /**
     * Keeps an authored protection zone in the same position relative to its
     * Nexus when an administrator moves that Nexus.
     */
    private static void translateProtectionWithNexus(
            YamlConfiguration yaml,
            String teamPath,
            int newX,
            int newZ
    ) {
        Integer previousX = integer(yaml.get(teamPath + ".nexus.x"));
        Integer previousZ = integer(yaml.get(teamPath + ".nexus.z"));
        Integer minimumX = integer(yaml.get(teamPath + ".protection.minimum.x"));
        Integer maximumX = integer(yaml.get(teamPath + ".protection.maximum.x"));
        Integer minimumZ = integer(yaml.get(teamPath + ".protection.minimum.z"));
        Integer maximumZ = integer(yaml.get(teamPath + ".protection.maximum.z"));
        if (previousX == null
                || previousZ == null
                || minimumX == null
                || maximumX == null
                || minimumZ == null
                || maximumZ == null) {
            return;
        }
        int deltaX = newX - previousX;
        int deltaZ = newZ - previousZ;
        yaml.set(teamPath + ".protection.minimum.x", minimumX + deltaX);
        yaml.set(teamPath + ".protection.maximum.x", maximumX + deltaX);
        yaml.set(teamPath + ".protection.minimum.z", minimumZ + deltaZ);
        yaml.set(teamPath + ".protection.maximum.z", maximumZ + deltaZ);
    }

    private static Integer integer(Object value) {
        if (!(value instanceof Number number)) {
            return null;
        }
        double decimal = number.doubleValue();
        int integer = number.intValue();
        return Double.isFinite(decimal)
                && Double.compare(decimal, integer) == 0
                ? integer
                : null;
    }

    private static String protectedRegionId(String value) {
        String checked = Objects.requireNonNull(value, "regionId")
                .trim()
                .toLowerCase(Locale.ROOT);
        if (!checked.matches("[a-z0-9_-]{1,40}")) {
            throw new IllegalArgumentException(
                    "Protected region IDs use 1-40 lower-case letters, digits, '_' or '-'");
        }
        return checked;
    }

    public void restore(EditResult edit) throws IOException {
        Objects.requireNonNull(edit, "edit");
        Path target = edit.target().toAbsolutePath().normalize();
        if (!target.startsWith(dataDirectory)) {
            throw new IllegalArgumentException("Map edit target escapes the plugin data directory");
        }
        writeAtomically(target, edit.previousContents());
    }

    private Path resolve(String relativeMapFile) {
        if (relativeMapFile == null
                || relativeMapFile.isBlank()
                || relativeMapFile.startsWith("/")
                || relativeMapFile.contains("..")
                || relativeMapFile.contains("\\")) {
            throw new IllegalArgumentException("Map file must be a safe relative path");
        }
        Path target = dataDirectory.resolve(relativeMapFile).normalize();
        if (!target.startsWith(dataDirectory)) {
            throw new IllegalArgumentException("Map file escapes the plugin data directory");
        }
        return target;
    }

    private Path createBackup(Path target, String mapId, byte[] contents) throws IOException {
        Path directory = dataDirectory.resolve("maps").resolve("backups").normalize();
        if (!directory.startsWith(dataDirectory)) {
            throw new IllegalArgumentException("Backup path escapes the plugin data directory");
        }
        Files.createDirectories(directory);
        String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")
                .withZone(java.time.ZoneOffset.UTC)
                .format(clock.instant());
        Path backup = directory.resolve(mapId + "-" + timestamp + ".yml");
        Files.write(backup, contents);
        return backup;
    }

    private void pruneBackups(String mapId) throws IOException {
        Path directory = dataDirectory.resolve("maps").resolve("backups");
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (Stream<Path> files = Files.list(directory)) {
            var backups = files
                    .filter(path -> path.getFileName().toString()
                            .startsWith(mapId + "-"))
                    .sorted(Comparator.comparing((Path path) ->
                            path.getFileName().toString()).reversed())
                    .toList();
            for (int index = MAX_BACKUPS_PER_MAP; index < backups.size(); index++) {
                Files.deleteIfExists(backups.get(index));
            }
        }
    }

    private static void writeAtomically(Path target, byte[] contents) throws IOException {
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(
                target.getParent(), target.getFileName().toString(), ".tmp");
        try {
            Files.write(temporary, contents);
            try {
                Files.move(
                        temporary,
                        target,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public record EditResult(Path target, Path backup, byte[] previousContents) {
        public EditResult {
            target = Objects.requireNonNull(target, "target").toAbsolutePath().normalize();
            backup = Objects.requireNonNull(backup, "backup").toAbsolutePath().normalize();
            previousContents = Objects.requireNonNull(previousContents, "previousContents").clone();
        }

        @Override
        public byte[] previousContents() {
            return previousContents.clone();
        }
    }
}
