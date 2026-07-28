package me.jadehypixel.annihilation.config;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Applies one-time, backed-up migrations to the extracted configuration bundle. */
final class ConfigurationBundleMigrator {
    static final int CURRENT_BUNDLE_VERSION = 6;
    private static final String MARKER = ".configuration-bundle-version";
    private static final String SCOUT_CLASS_PHYSICS = "mechanics.grapple.physics";
    private static final String SCOUT_ROOT_PHYSICS = "classes.scout.grapple.physics";
    private static final Map<String, Double> SCOUT_PHYSICS_DEFAULT_MIGRATIONS = Map.of(
            "horizontal-multiplier", 0.26D,
            "vertical-difference-multiplier", 0.04D,
            "distance-vertical-multiplier", 0.0167D,
            "vertical-boost", 0.15D);
    private static final DateTimeFormatter BACKUP_TIME = DateTimeFormatter
            .ofPattern("uuuuMMdd-HHmmss")
            .withZone(ZoneOffset.UTC);

    private final Path dataDirectory;
    private final ClassLoader resourceLoader;
    private final Clock clock;

    ConfigurationBundleMigrator(Path dataDirectory, ClassLoader resourceLoader, Clock clock) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
        this.resourceLoader = Objects.requireNonNull(resourceLoader, "resourceLoader");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    void migrateIfRequired(java.util.List<ConfigurationProblem> problems) {
        Path config = dataDirectory.resolve("config.yml");
        Path marker = dataDirectory.resolve(MARKER);
        if (!Files.isRegularFile(config)) {
            return;
        }

        try {
            int markedVersion = readMarker(marker);
            if (markedVersion >= CURRENT_BUNDLE_VERSION) {
                return;
            }
            YamlConfiguration legacy = new YamlConfiguration();
            legacy.load(config.toFile());
            backupExistingYaml();
            if (markedVersion < 1) {
                for (ClassId classId : OfficialClassIds.ALL) {
                    migrateClass(legacy, classId);
                }
            }
            if (markedVersion < 2) {
                migrateActiveMap();
            }
            if (markedVersion < 3) {
                migrateScoutPhysics(legacy);
            }
            if (markedVersion < 4) {
                migrateBossPortalIds();
            }
            if (markedVersion < 5) {
                migrateTeamQueueWindow();
            }
            if (markedVersion < 6
                    && PluginConfigurationMigrator.migrate(legacy)) {
                saveAtomically(legacy, config);
            }
            writeAtomically(marker, Integer.toString(CURRENT_BUNDLE_VERSION) + System.lineSeparator());
        } catch (IOException | InvalidConfigurationException | RuntimeException exception) {
            problems.add(ConfigurationProblem.error("<migration>", "<root>",
                    "Could not migrate the configuration bundle: " + exception.getMessage()));
        }
    }

    private void migrateBossPortalIds()
            throws IOException, InvalidConfigurationException {
        Path gameplayPath = dataDirectory.resolve("gameplay.yml");
        if (!Files.isRegularFile(gameplayPath)) {
            return;
        }
        YamlConfiguration gameplay = new YamlConfiguration();
        gameplay.load(gameplayPath.toFile());
        List<String> portals = gameplay.getStringList("boss-system.enabled-portal-ids");
        if (portals.equals(List.of("central"))) {
            gameplay.set("boss-system.enabled-portal-ids",
                    List.of("central", "secondary"));
            saveAtomically(gameplay, gameplayPath);
        }
    }

    private void migrateTeamQueueWindow()
            throws IOException, InvalidConfigurationException {
        Path teamsPath = dataDirectory.resolve("teams.yml");
        if (Files.isRegularFile(teamsPath)) {
            YamlConfiguration teams = new YamlConfiguration();
            teams.load(teamsPath.toFile());
            teams.set("balance.enabled", true);
            teams.set("balance.maximum-size-difference", 2);
            saveAtomically(teams, teamsPath);
        }

        Path lobbyPath = dataDirectory.resolve("lobby.yml");
        if (Files.isRegularFile(lobbyPath)) {
            YamlConfiguration lobby = new YamlConfiguration();
            lobby.load(lobbyPath.toFile());
            lobby.set("queue.enabled", true);
            saveAtomically(lobby, lobbyPath);
        }
    }

    private void migrateActiveMap() throws IOException, InvalidConfigurationException {
        Path mapsPath = dataDirectory.resolve("maps.yml");
        if (Files.isRegularFile(mapsPath)) {
            YamlConfiguration maps = new YamlConfiguration();
            maps.load(mapsPath.toFile());
            if ("coastal".equals(maps.getString("default-map"))) {
                maps.set("default-map", "siege-1v1");
            }
            maps.set("maps.coastal", null);
            maps.set("maps.siege-1v1.enabled", true);
            maps.set("maps.siege-1v1.file", "maps/siege-1v1.yml");
            maps.set("maps.siege-1v1.vote-icon", "minecraft:filled_map");
            saveAtomically(maps, mapsPath);
        }

        Path lobbyPath = dataDirectory.resolve("lobby.yml");
        if (Files.isRegularFile(lobbyPath)) {
            YamlConfiguration lobby = new YamlConfiguration();
            lobby.load(lobbyPath.toFile());
            if ("coastal".equals(lobby.getString("map-voting.default-map"))) {
                lobby.set("map-voting.default-map", "siege-1v1");
                saveAtomically(lobby, lobbyPath);
            }
        }
    }

    private void migrateScoutPhysics(YamlConfiguration root)
            throws IOException, InvalidConfigurationException {
        Path scoutPath = dataDirectory.resolve("classes/scout.yml");
        if (!Files.isRegularFile(scoutPath)) {
            return;
        }
        YamlConfiguration scout = new YamlConfiguration();
        scout.load(scoutPath.toFile());
        ConfigurationSection physics = scout.getConfigurationSection(SCOUT_CLASS_PHYSICS);
        if (physics == null) {
            return;
        }

        for (String key : physics.getKeys(false)) {
            Object value = physics.get(key);
            if (value instanceof Number number
                    && SCOUT_PHYSICS_DEFAULT_MIGRATIONS.containsKey(key)) {
                double oldDefault = switch (key) {
                    case "horizontal-multiplier" -> 0.28D;
                    case "vertical-difference-multiplier" -> 0.12D;
                    case "distance-vertical-multiplier" -> 0.05D;
                    case "vertical-boost" -> 0.45D;
                    default -> throw new IllegalStateException("Unexpected Scout physics key " + key);
                };
                if (Double.compare(number.doubleValue(), oldDefault) == 0) {
                    value = SCOUT_PHYSICS_DEFAULT_MIGRATIONS.get(key);
                }
            }
            root.set(SCOUT_ROOT_PHYSICS + "." + key, value);
            physics.set(key, null);
        }
        if (physics.getKeys(false).isEmpty()) {
            scout.set(SCOUT_CLASS_PHYSICS, null);
        }
        saveAtomically(root, dataDirectory.resolve("config.yml"));
        saveAtomically(scout, scoutPath);
    }

    private int readMarker(Path marker) throws IOException {
        if (!Files.isRegularFile(marker)) {
            return 0;
        }
        try {
            return Integer.parseInt(Files.readString(marker, StandardCharsets.UTF_8).trim());
        } catch (NumberFormatException exception) {
            throw new IOException("Invalid bundle migration marker", exception);
        }
    }

    private void backupExistingYaml() throws IOException {
        Path backup = dataDirectory.resolve("backups")
                .resolve("config-" + BACKUP_TIME.format(Instant.now(clock)));
        int suffix = 1;
        while (Files.exists(backup)) {
            backup = dataDirectory.resolve("backups")
                    .resolve("config-" + BACKUP_TIME.format(Instant.now(clock)) + "-" + suffix++);
        }
        Files.createDirectories(backup);
        try (var paths = Files.walk(dataDirectory)) {
            for (Path source : paths.filter(Files::isRegularFile).toList()) {
                if (!source.getFileName().toString().endsWith(".yml")
                        || source.startsWith(dataDirectory.resolve("backups"))) {
                    continue;
                }
                Path relative = dataDirectory.relativize(source);
                Path target = backup.resolve(relative).normalize();
                if (!target.startsWith(backup)) {
                    throw new IOException("Backup path escaped backup directory: " + relative);
                }
                Files.createDirectories(target.getParent());
                Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
            }
        }
    }

    private void migrateClass(YamlConfiguration legacy, ClassId classId)
            throws IOException, InvalidConfigurationException {
        String resourcePath = "classes/" + classId.value() + ".yml";
        Path target = dataDirectory.resolve(resourcePath).normalize();
        if (!target.startsWith(dataDirectory) || Files.isRegularFile(target)) {
            return;
        }
        YamlConfiguration output = loadResource(resourcePath);
        ConfigurationSection oldMechanics = legacy.getConfigurationSection("classes." + classId.value());
        Files.createDirectories(target.getParent());
        ConfigurationSection defaultMechanics = output.getConfigurationSection("mechanics");
        if (oldMechanics == null || defaultMechanics != null
                && sectionMap(oldMechanics).equals(sectionMap(defaultMechanics))) {
            copyResourceAtomically(resourcePath, target);
            return;
        }
        output.set("mechanics", sectionMap(oldMechanics));
        Path temporary = Files.createTempFile(target.getParent(), classId.value(), ".yml.tmp");
        try {
            output.save(temporary.toFile());
            moveAtomically(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private void copyResourceAtomically(String resourcePath, Path target) throws IOException {
        try (InputStream input = resourceLoader.getResourceAsStream(resourcePath)) {
            if (input == null) {
                throw new IOException("Missing packaged migration resource " + resourcePath);
            }
            Path temporary = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
            try {
                Files.copy(input, temporary, StandardCopyOption.REPLACE_EXISTING);
                moveAtomically(temporary, target);
            } finally {
                Files.deleteIfExists(temporary);
            }
        }
    }

    private YamlConfiguration loadResource(String path) throws IOException, InvalidConfigurationException {
        try (InputStream input = resourceLoader.getResourceAsStream(path)) {
            if (input == null) {
                throw new IOException("Missing packaged migration resource " + path);
            }
            YamlConfiguration yaml = new YamlConfiguration();
            try (InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                yaml.load(reader);
            }
            return yaml;
        }
    }

    private static Map<String, Object> sectionMap(ConfigurationSection section) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (String key : section.getKeys(false)) {
            Object value = section.get(key);
            values.put(key, value instanceof ConfigurationSection child ? sectionMap(child) : value);
        }
        return values;
    }

    private static void writeAtomically(Path target, String content) throws IOException {
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
        try {
            Files.writeString(temporary, content, StandardCharsets.UTF_8);
            moveAtomically(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void saveAtomically(YamlConfiguration configuration, Path target) throws IOException {
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
        try {
            configuration.save(temporary.toFile());
            moveAtomically(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void moveAtomically(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(source, target);
        }
    }
}
