package me.jadehypixel.annihilation.map.workshop;

import me.jadehypixel.annihilation.config.ConfigurationManager;
import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.map.MapTemplateRepository;
import me.jadehypixel.annihilation.map.WorldTemplatePackager;
import me.jadehypixel.annihilation.portal.MapFeatureStore;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** Atomic external-template, registry, activation, and rollback persistence. */
final class MapPublicationFiles {
    private static final int MAXIMUM_BACKUPS = 10;
    private static final String TEMPLATE_ROOT = "map-templates";

    private final ConfigurationManager configurations;
    private final Path dataDirectory;
    private final MapTemplateRepository templates;

    MapPublicationFiles(
            JavaPlugin plugin,
            ConfigurationManager configurations
    ) {
        JavaPlugin checkedPlugin = Objects.requireNonNull(plugin, "plugin");
        this.configurations = Objects.requireNonNull(
                configurations, "configurations");
        dataDirectory = checkedPlugin.getDataFolder().toPath()
                .toAbsolutePath()
                .normalize();
        templates = new MapTemplateRepository(checkedPlugin);
    }

    Set<String> registeredMapIds() {
        try {
            ConfigurationSection maps = loadYaml(resolve("maps.yml"))
                    .getConfigurationSection("maps");
            if (maps != null) {
                return Set.copyOf(maps.getKeys(false));
            }
        } catch (IOException exception) {
            // Fall through to the last known-good snapshot.
        }
        Object value = configurations.active().require("maps.yml")
                .value("maps")
                .orElse(Map.of());
        if (!(value instanceof Map<?, ?> maps)) {
            return Set.of();
        }
        return maps.keySet().stream()
                .map(String::valueOf)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    SourceMap sourceMap(String mapId) {
        String checked = MapWorkshopService.validateId(mapId);
        String prefix = "maps." + checked + ".";
        try {
            YamlConfiguration registry = loadYaml(resolve("maps.yml"));
            String relative = requireText(registry, prefix + "file");
            Path definition = resolve(relative);
            YamlConfiguration yaml = loadYaml(definition);
            return new SourceMap(
                    requireText(yaml, "display-name"),
                    definition,
                    relative,
                    requireText(yaml, "world.template"));
        } catch (IOException exception) {
            throw new IllegalArgumentException(
                    "Could not read registered map " + checked, exception);
        }
    }

    YamlConfiguration sourceDefinition(SourceMap source) throws IOException {
        SourceMap checked = Objects.requireNonNull(source, "source");
        YamlConfiguration yaml = loadYaml(checked.definitionFile());
        ConfigurationDocument merged = configurations.active()
                .documents()
                .get(checked.relativeDefinitionFile());
        if (merged != null) {
            applyMissingValues(yaml, "", merged.values());
        }
        return yaml;
    }

    private static void applyMissingValues(
            YamlConfiguration yaml,
            String prefix,
            Map<String, Object> values
    ) {
        values.forEach((key, value) -> {
            String path = prefix.isEmpty() ? key : prefix + "." + key;
            if (value instanceof Map<?, ?> nested) {
                Map<String, Object> children = new LinkedHashMap<>();
                nested.forEach((childKey, childValue) ->
                        children.put(String.valueOf(childKey), childValue));
                applyMissingValues(yaml, path, children);
            } else if (!yaml.contains(path)) {
                yaml.set(path, value);
            }
        });
    }

    PublicationWrite write(MapWorkshopService.PublicationPlan plan)
            throws IOException {
        MapWorkshopService.PublicationPlan checked =
                Objects.requireNonNull(plan, "plan");
        Path template = templates.externalPath(
                TEMPLATE_ROOT + "/" + checked.targetMapId() + ".zip");
        String mapRelative = registeredMapFile(checked.targetMapId())
                .orElse("maps/" + checked.targetMapId() + ".yml");
        Path mapFile = resolve(mapRelative);
        Path registry = resolve("maps.yml");
        Path backupDirectory = createBackupDirectory();
        List<BackupEntry> backups = List.of(
                backup(template, backupDirectory.resolve("template.zip")),
                backup(mapFile, backupDirectory.resolve("map.yml")),
                backup(registry, backupDirectory.resolve("maps.yml")));
        try {
            WorldTemplatePackager.PackageResult packageResult =
                    WorldTemplatePackager.packageWorld(
                            checked.worldDirectory(), template);
            YamlConfiguration map =
                    loadYaml(checked.draft().definitionFile());
            preparePublishedDefinition(
                    map,
                    checked.targetMapId(),
                    checked.displayName());
            writeYamlAtomically(map, mapFile);

            YamlConfiguration maps = loadYaml(registry);
            String prefix = "maps." + checked.targetMapId() + ".";
            maps.set(prefix + "enabled", true);
            maps.set(prefix + "file", mapRelative);
            if (!maps.contains(prefix + "vote-icon")) {
                maps.set(prefix + "vote-icon", "minecraft:filled_map");
            }
            writeYamlAtomically(maps, registry);
            pruneBackups();
            return new PublicationWrite(
                    checked,
                    backupDirectory,
                    backups,
                    packageResult);
        } catch (IOException | RuntimeException error) {
            restore(backups);
            throw error;
        }
    }

    static void preparePublishedDefinition(
            YamlConfiguration map,
            String targetMapId,
            String displayName
    ) {
        YamlConfiguration checkedMap = Objects.requireNonNull(map, "map");
        String checkedId = MapWorkshopService.validateId(targetMapId);
        String publishedWorld = MapWorkshopService.publishedWorldName(checkedId);
        checkedMap.set("id", checkedId);
        checkedMap.set(
                "display-name",
                MapWorkshopService.requireDisplayName(displayName));
        checkedMap.set("world.name", publishedWorld);
        checkedMap.set(
                "world.template",
                TEMPLATE_ROOT + "/" + checkedId + ".zip");
        checkedMap.set("workshop", null);
        MapFeatureStore.retargetArenaWorld(checkedMap, publishedWorld);
    }

    void rollback(PublicationWrite write) throws IOException {
        restore(Objects.requireNonNull(write, "write").backups());
    }

    ActivationWrite activate(String mapId) throws IOException {
        String checkedId = MapWorkshopService.validateId(mapId);
        if (!registeredMapIds().contains(checkedId)) {
            throw new IllegalArgumentException(
                    "Map is not registered: " + checkedId);
        }
        Path registry = resolve("maps.yml");
        Path lobby = resolve("lobby.yml");
        Path backupDirectory = createBackupDirectory();
        List<BackupEntry> backups = List.of(
                backup(registry, backupDirectory.resolve("maps.yml")),
                backup(lobby, backupDirectory.resolve("lobby.yml")));
        try {
            YamlConfiguration maps = loadYaml(registry);
            maps.set("default-map", checkedId);
            writeYamlAtomically(maps, registry);
            YamlConfiguration lobbyYaml = loadYaml(lobby);
            lobbyYaml.set("map-voting.default-map", checkedId);
            writeYamlAtomically(lobbyYaml, lobby);
            pruneBackups();
            return new ActivationWrite(checkedId, backups);
        } catch (IOException | RuntimeException error) {
            restore(backups);
            throw error;
        }
    }

    void rollback(ActivationWrite write) throws IOException {
        restore(Objects.requireNonNull(write, "write").backups());
    }

    private Optional<String> registeredMapFile(String mapId) {
        try {
            return Optional.ofNullable(loadYaml(resolve("maps.yml"))
                    .getString("maps." + mapId + ".file"));
        } catch (IOException exception) {
            return configurations.active().require("maps.yml")
                    .value("maps." + mapId + ".file")
                    .filter(String.class::isInstance)
                    .map(String.class::cast);
        }
    }

    private Path resolve(String relative) {
        if (relative == null
                || relative.isBlank()
                || relative.startsWith("/")
                || relative.contains("..")
                || relative.contains("\\")) {
            throw new IllegalArgumentException("Unsafe plugin data path");
        }
        Path target = dataDirectory.resolve(relative).normalize();
        if (!target.startsWith(dataDirectory)) {
            throw new IllegalArgumentException(
                    "Plugin data path escapes its directory");
        }
        return target;
    }

    static YamlConfiguration loadYaml(Path path) throws IOException {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(path.toFile());
        } catch (InvalidConfigurationException exception) {
            throw new IOException("Invalid YAML in " + path, exception);
        }
        return yaml;
    }

    static void writeYamlAtomically(
            YamlConfiguration yaml,
            Path target
    ) throws IOException {
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(
                target.getParent(), target.getFileName().toString(), ".tmp");
        try {
            Files.write(
                    temporary,
                    yaml.saveToString().getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(
                        temporary,
                        target,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(
                        temporary,
                        target,
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    static String requireText(YamlConfiguration yaml, String path) {
        String value = yaml.getString(path);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing map value " + path);
        }
        return value;
    }

    private Path createBackupDirectory() throws IOException {
        Path root = resolve("maps/backups");
        Files.createDirectories(root);
        String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")
                .withZone(java.time.ZoneOffset.UTC)
                .format(Instant.now());
        Path directory = root.resolve(
                "publish-" + timestamp + "-" + UUID.randomUUID());
        Files.createDirectory(directory);
        return directory;
    }

    private static BackupEntry backup(Path target, Path backup)
            throws IOException {
        if (!Files.exists(target)) {
            return new BackupEntry(target, backup, false);
        }
        Files.createDirectories(backup.getParent());
        Files.copy(target, backup, StandardCopyOption.REPLACE_EXISTING);
        return new BackupEntry(target, backup, true);
    }

    private static void restore(List<BackupEntry> entries) throws IOException {
        IOException failure = null;
        for (BackupEntry entry : entries) {
            try {
                if (entry.existed()) {
                    Files.createDirectories(entry.target().getParent());
                    Files.copy(
                            entry.backup(),
                            entry.target(),
                            StandardCopyOption.REPLACE_EXISTING);
                } else {
                    Files.deleteIfExists(entry.target());
                }
            } catch (IOException exception) {
                if (failure == null) {
                    failure = exception;
                } else {
                    failure.addSuppressed(exception);
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    private void pruneBackups() throws IOException {
        Path root = resolve("maps/backups");
        if (!Files.isDirectory(root)) {
            return;
        }
        try (Stream<Path> paths = Files.list(root)) {
            List<Path> backups = paths
                    .filter(Files::isDirectory)
                    .filter(path -> path.getFileName().toString()
                            .startsWith("publish-"))
                    .sorted(Comparator.comparing(
                            (Path path) -> path.getFileName().toString())
                            .reversed())
                    .toList();
            for (int index = MAXIMUM_BACKUPS;
                    index < backups.size();
                    index++) {
                deleteTree(backups.get(index));
            }
        }
    }

    private static void deleteTree(Path root) throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    record SourceMap(
            String displayName,
            Path definitionFile,
            String relativeDefinitionFile,
            String templatePath
    ) {
    }

    private record BackupEntry(Path target, Path backup, boolean existed) {
        private BackupEntry {
            target = target.toAbsolutePath().normalize();
            backup = backup.toAbsolutePath().normalize();
        }
    }

    record PublicationWrite(
            MapWorkshopService.PublicationPlan plan,
            Path backupDirectory,
            List<BackupEntry> backups,
            WorldTemplatePackager.PackageResult packageResult
    ) {
        PublicationWrite {
            Objects.requireNonNull(plan, "plan");
            backupDirectory = Objects.requireNonNull(
                    backupDirectory, "backupDirectory");
            backups = List.copyOf(backups);
            Objects.requireNonNull(packageResult, "packageResult");
        }
    }

    record ActivationWrite(String mapId, List<BackupEntry> backups) {
        ActivationWrite {
            mapId = MapWorkshopService.validateId(mapId);
            backups = List.copyOf(backups);
        }
    }
}
