package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.map.WorldTemplateInstaller;
import org.bukkit.Location;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/** Bounded, atomic persistence for operator-authored lobby worlds and spawns. */
public final class LobbySpawnEditor {
    private static final int MAX_BACKUPS = 10;

    private final Path dataDirectory;
    private final Clock clock;

    public LobbySpawnEditor(Path dataDirectory) {
        this(dataDirectory, Clock.systemUTC());
    }

    LobbySpawnEditor(Path dataDirectory, Clock clock) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory")
                .toAbsolutePath()
                .normalize();
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public EditResult writeSpawn(
            LobbyArea area,
            int slot,
            Location location
    ) throws IOException, InvalidConfigurationException {
        Objects.requireNonNull(area, "area");
        Location checked = Objects.requireNonNull(location, "location");
        if (checked.getWorld() == null) {
            throw new IllegalArgumentException("Lobby spawn has no world");
        }
        if (area == LobbyArea.VOTING && slot != 1) {
            throw new IllegalArgumentException("The voting lobby has one spawn");
        }
        if (slot < 1 || slot > 4) {
            throw new IllegalArgumentException("Lobby spawn slot must be from 1 to 4");
        }

        LoadedLobby loaded = load();
        String expectedWorld = loaded.yaml().getString("worlds." + area.yamlKey());
        if (!checked.getWorld().getName().equals(expectedWorld)) {
            throw new IllegalArgumentException("Stand in configured " + area.displayName()
                    + " world '" + expectedWorld + "' or set it first with /annilobby setworld "
                    + area.yamlKey());
        }

        if (area == LobbyArea.LOBBY) {
            writeLobbySpawn(loaded.yaml(), slot, checked);
        } else {
            loaded.yaml().set("spawns.voting", locationValues(checked));
        }
        return save(loaded);
    }

    /** Replaces every random main-lobby spawn with one authoritative location. */
    public EditResult writeAllLobbySpawns(Location location)
            throws IOException, InvalidConfigurationException {
        Location checked = Objects.requireNonNull(location, "location");
        if (checked.getWorld() == null) {
            throw new IllegalArgumentException("Lobby spawn has no world");
        }
        LoadedLobby loaded = load();
        String expectedWorld = loaded.yaml().getString("worlds.lobby");
        if (!checked.getWorld().getName().equals(expectedWorld)) {
            throw new IllegalArgumentException("Stand in configured Main Lobby world '"
                    + expectedWorld + "' or set it first with /annilobby setworld lobby");
        }

        List<Map<String, Object>> spawns = List.of(
                locationValues(checked), locationValues(checked),
                locationValues(checked), locationValues(checked));
        loaded.yaml().set("spawns.lobby", spawns);
        return save(loaded);
    }

    public EditResult writeWorld(
            LobbyArea area,
            String worldName
    ) throws IOException, InvalidConfigurationException {
        Objects.requireNonNull(area, "area");
        String checkedWorld = WorldTemplateInstaller.validateWorldName(worldName);
        LoadedLobby loaded = load();
        loaded.yaml().set("worlds." + area.yamlKey(), checkedWorld);
        return save(loaded);
    }

    public void restore(EditResult edit) throws IOException {
        Objects.requireNonNull(edit, "edit");
        Path target = edit.target().toAbsolutePath().normalize();
        if (!target.startsWith(dataDirectory)) {
            throw new IllegalArgumentException(
                    "Lobby edit target escapes the plugin data directory");
        }
        writeAtomically(target, edit.previousContents());
    }

    private LoadedLobby load() throws IOException, InvalidConfigurationException {
        Path target = resolveLobby();
        byte[] previous = Files.readAllBytes(target);
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(new String(previous, StandardCharsets.UTF_8));
        return new LoadedLobby(target, previous, yaml);
    }

    private EditResult save(LoadedLobby loaded) throws IOException {
        Path backup = createBackup(loaded.previousContents());
        writeAtomically(
                loaded.target(),
                loaded.yaml().saveToString().getBytes(StandardCharsets.UTF_8));
        pruneBackups();
        return new EditResult(loaded.target(), backup, loaded.previousContents());
    }

    private static void writeLobbySpawn(
            YamlConfiguration yaml,
            int slot,
            Location location
    ) {
        List<Map<String, Object>> spawns = new ArrayList<>();
        List<?> configured = yaml.getList("spawns.lobby");
        if (configured != null) {
            for (Object value : configured) {
                if (!(value instanceof Map<?, ?> map)) {
                    throw new IllegalArgumentException(
                            "spawns.lobby entries must be coordinate sections");
                }
                Map<String, Object> copy = new LinkedHashMap<>();
                map.forEach((key, coordinate) ->
                        copy.put(String.valueOf(key), coordinate));
                spawns.add(copy);
            }
        }
        if (spawns.isEmpty()) {
            spawns.add(locationValues(location));
        }
        if (spawns.size() > 4) {
            throw new IllegalArgumentException("spawns.lobby may contain at most four points");
        }
        Map<String, Object> primary = new LinkedHashMap<>(spawns.get(0));
        while (spawns.size() < 4) {
            spawns.add(new LinkedHashMap<>(primary));
        }
        spawns.set(slot - 1, locationValues(location));
        yaml.set("spawns.lobby", spawns);
    }

    private static Map<String, Object> locationValues(Location location) {
        Map<String, Object> point = new LinkedHashMap<>();
        point.put("x", location.getX());
        point.put("y", location.getY());
        point.put("z", location.getZ());
        return point;
    }

    private Path resolveLobby() {
        Path target = dataDirectory.resolve("lobby.yml").normalize();
        if (!target.startsWith(dataDirectory)) {
            throw new IllegalArgumentException(
                    "Lobby configuration path escapes the plugin data directory");
        }
        return target;
    }

    private Path createBackup(byte[] contents) throws IOException {
        Path directory = dataDirectory.resolve("lobby").resolve("backups").normalize();
        if (!directory.startsWith(dataDirectory)) {
            throw new IllegalArgumentException("Lobby backup path escapes the plugin data directory");
        }
        Files.createDirectories(directory);
        String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")
                .withZone(ZoneOffset.UTC)
                .format(clock.instant());
        Path backup = directory.resolve("lobby-" + timestamp + ".yml");
        Files.write(backup, contents);
        return backup;
    }

    private void pruneBackups() throws IOException {
        Path directory = dataDirectory.resolve("lobby").resolve("backups");
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (Stream<Path> files = Files.list(directory)) {
            var backups = files
                    .filter(path -> path.getFileName().toString()
                            .startsWith("lobby-"))
                    .sorted(Comparator.comparing((Path path) ->
                            path.getFileName().toString()).reversed())
                    .toList();
            for (int index = MAX_BACKUPS; index < backups.size(); index++) {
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

    private record LoadedLobby(
            Path target,
            byte[] previousContents,
            YamlConfiguration yaml
    ) {
        private LoadedLobby {
            target = Objects.requireNonNull(target, "target");
            previousContents = Objects.requireNonNull(previousContents, "previousContents").clone();
            yaml = Objects.requireNonNull(yaml, "yaml");
        }

        @Override
        public byte[] previousContents() {
            return previousContents.clone();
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
