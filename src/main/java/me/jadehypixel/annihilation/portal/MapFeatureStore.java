package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Atomic editor/reader for map-owned portal and boss-world anchors. It augments
 * the active map YAML instead of creating a parallel map registry.
 */
public final class MapFeatureStore {
    private final Path dataRoot;
    private final String relativeMapFile;
    private final String expectedMapId;

    public MapFeatureStore(Path dataRoot, String relativeMapFile, String expectedMapId) {
        this.dataRoot = Objects.requireNonNull(dataRoot, "dataRoot")
                .toAbsolutePath().normalize();
        this.relativeMapFile = safeRelative(relativeMapFile);
        this.expectedMapId = Objects.requireNonNull(expectedMapId, "expectedMapId");
    }

    public Snapshot load(String configuredBossWorld) {
        YamlConfiguration yaml = read();
        EnumMap<TeamId, BlockBox> classPortals = new EnumMap<>(TeamId.class);
        for (TeamId team : TeamId.values()) {
            String path = "teams." + team.name().toLowerCase(Locale.ROOT) + ".class-portal";
            box(yaml, path).ifPresent(value -> classPortals.put(team, value));
        }
        Map<String, BossPortalAnchor> bossPortals = new LinkedHashMap<>();
        var portals = yaml.getConfigurationSection("boss-system.portals");
        if (portals != null) {
            for (String id : portals.getKeys(false)) {
                String path = "boss-system.portals." + id;
                String world = yaml.getString(path + ".world.name");
                if (world == null) {
                    continue;
                }
                bossPortals.put(id, new BossPortalAnchor(
                        id, world,
                        requiredInteger(yaml, path + ".center.x"),
                        requiredInteger(yaml, path + ".center.y"),
                        requiredInteger(yaml, path + ".center.z")));
            }
        }
        String worldName = yaml.getString("boss-system.world.name", configuredBossWorld);
        BossWorldAnchors anchors = new BossWorldAnchors(
                worldName,
                position(yaml, "boss-system.world.boss-spawn"),
                position(yaml, "boss-system.world.player-spawn"),
                position(yaml, "boss-system.world.spectator-spawn"),
                position(yaml, "boss-system.world.arena.minimum"),
                position(yaml, "boss-system.world.arena.maximum"));
        return new Snapshot(classPortals, bossPortals, anchors);
    }

    public static Snapshot empty(String bossWorldName) {
        return new Snapshot(
                Map.of(),
                Map.of(),
                new BossWorldAnchors(
                        Objects.requireNonNull(bossWorldName, "bossWorldName"),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty()));
    }

    public void saveClassPortal(TeamId team, BlockBox box) {
        YamlConfiguration yaml = read();
        String path = "teams." + team.name().toLowerCase(Locale.ROOT) + ".class-portal";
        if (!yaml.isConfigurationSection(
                "teams." + team.name().toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException(
                    "This map does not configure " + team.name().toLowerCase(Locale.ROOT)
                            + " team.");
        }
        writeBox(yaml, path, box);
        write(yaml);
    }

    public void saveBossPortal(BossPortalAnchor anchor) {
        YamlConfiguration yaml = read();
        String path = "boss-system.portals." + anchor.id();
        yaml.set(path + ".world.name", anchor.worldName());
        yaml.set(path + ".world.uuid", null);
        yaml.set(path + ".center.x", anchor.x());
        yaml.set(path + ".center.y", anchor.y());
        yaml.set(path + ".center.z", anchor.z());
        write(yaml);
    }

    /**
     * Retargets arena-owned feature metadata when a map is cloned into a
     * workshop or published under its disposable runtime world name.
     */
    public static void retargetArenaWorld(
            YamlConfiguration yaml,
            String worldName
    ) {
        YamlConfiguration checkedYaml = Objects.requireNonNull(yaml, "yaml");
        String checkedWorld = Objects.requireNonNull(worldName, "worldName").trim();
        if (checkedWorld.isEmpty()) {
            throw new IllegalArgumentException("Portal world cannot be blank");
        }
        var teams = checkedYaml.getConfigurationSection("teams");
        if (teams != null) {
            for (String team : teams.getKeys(false)) {
                String path = "teams." + team + ".class-portal";
                if (checkedYaml.isConfigurationSection(path)) {
                    checkedYaml.set(path + ".world", checkedWorld);
                }
            }
        }
        var portals = checkedYaml.getConfigurationSection("boss-system.portals");
        if (portals != null) {
            for (String id : portals.getKeys(false)) {
                String path = "boss-system.portals." + id + ".world";
                checkedYaml.set(path + ".name", checkedWorld);
                checkedYaml.set(path + ".uuid", null);
            }
        }
    }

    public void saveBossWorldPosition(
            String worldName,
            BossWorldPosition type,
            Location location
    ) {
        Location checked = Objects.requireNonNull(location, "location");
        if (checked.getWorld() == null || !checked.getWorld().getName().equals(worldName)) {
            throw new IllegalArgumentException("Stand in configured boss world '" + worldName + "'");
        }
        YamlConfiguration yaml = read();
        yaml.set("boss-system.world.name", worldName);
        String path = "boss-system.world." + type.path();
        yaml.set(path + ".x", checked.getX());
        yaml.set(path + ".y", checked.getY());
        yaml.set(path + ".z", checked.getZ());
        yaml.set(path + ".yaw", checked.getYaw());
        yaml.set(path + ".pitch", checked.getPitch());
        write(yaml);
    }

    private YamlConfiguration read() {
        Path file = resolve();
        if (!Files.isRegularFile(file)) {
            throw new IllegalStateException("Map file does not exist: " + file);
        }
        try {
            String contents = Files.readString(file, StandardCharsets.UTF_8);
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(contents);
            if (!expectedMapId.equals(yaml.getString("id"))) {
                throw new IllegalStateException("Map ID does not match " + file);
            }
            return yaml;
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalStateException("Could not read map configuration", exception);
        }
    }

    private void write(YamlConfiguration yaml) {
        Path target = resolve();
        try {
            Files.createDirectories(target.getParent());
            Path temporary = Files.createTempFile(target.getParent(), "map-feature-", ".tmp");
            try {
                Files.writeString(temporary, yaml.saveToString(), StandardCharsets.UTF_8);
                try {
                    Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
                            StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not persist map features", exception);
        }
    }

    private Path resolve() {
        Path target = dataRoot.resolve(relativeMapFile).normalize();
        if (!target.startsWith(dataRoot)) {
            throw new IllegalArgumentException("Map feature path escapes data directory");
        }
        return target;
    }

    private static Optional<BlockBox> box(YamlConfiguration yaml, String path) {
        String world = yaml.getString(path + ".world");
        if (world == null) {
            return Optional.empty();
        }
        return Optional.of(new BlockBox(
                world,
                requiredInteger(yaml, path + ".minimum.x"),
                requiredInteger(yaml, path + ".maximum.x"),
                requiredInteger(yaml, path + ".minimum.y"),
                requiredInteger(yaml, path + ".maximum.y"),
                requiredInteger(yaml, path + ".minimum.z"),
                requiredInteger(yaml, path + ".maximum.z")));
    }

    private static void writeBox(YamlConfiguration yaml, String path, BlockBox box) {
        yaml.set(path + ".world", box.worldName());
        yaml.set(path + ".minimum.x", box.minimumX());
        yaml.set(path + ".minimum.y", box.minimumY());
        yaml.set(path + ".minimum.z", box.minimumZ());
        yaml.set(path + ".maximum.x", box.maximumX());
        yaml.set(path + ".maximum.y", box.maximumY());
        yaml.set(path + ".maximum.z", box.maximumZ());
    }

    private static Optional<BossWorldAnchors.Position> position(
            YamlConfiguration yaml,
            String path
    ) {
        if (!yaml.contains(path + ".x")
                || !yaml.contains(path + ".y")
                || !yaml.contains(path + ".z")) {
            return Optional.empty();
        }
        return Optional.of(new BossWorldAnchors.Position(
                yaml.getDouble(path + ".x"),
                yaml.getDouble(path + ".y"),
                yaml.getDouble(path + ".z"),
                (float) yaml.getDouble(path + ".yaw", 0.0D),
                (float) yaml.getDouble(path + ".pitch", 0.0D)));
    }

    private static String safeRelative(String value) {
        String checked = Objects.requireNonNull(value, "relativeMapFile");
        if (checked.isBlank() || checked.startsWith("/") || checked.contains("..")
                || checked.contains("\\")) {
            throw new IllegalArgumentException("Map file must be a safe relative path");
        }
        return checked;
    }

    private static int requiredInteger(YamlConfiguration yaml, String path) {
        Object value = yaml.get(path);
        if (!(value instanceof Number number)
                || !Double.isFinite(number.doubleValue())
                || Double.compare(number.doubleValue(), number.intValue()) != 0) {
            throw new IllegalArgumentException(
                    "Expected integer map feature value " + path);
        }
        return number.intValue();
    }

    public record Snapshot(
            Map<TeamId, BlockBox> classPortals,
            Map<String, BossPortalAnchor> bossPortals,
            BossWorldAnchors bossWorld
    ) {
        public Snapshot {
            classPortals = Map.copyOf(classPortals);
            bossPortals = Map.copyOf(bossPortals);
            Objects.requireNonNull(bossWorld, "bossWorld");
        }

        public Snapshot inArenaWorld(String runtimeWorldName) {
            String checkedWorld = Objects.requireNonNull(
                    runtimeWorldName, "runtimeWorldName").trim();
            if (checkedWorld.isEmpty()) {
                throw new IllegalArgumentException("Runtime arena world cannot be blank");
            }
            EnumMap<TeamId, BlockBox> retargetedClassPortals =
                    new EnumMap<>(TeamId.class);
            classPortals.forEach((team, box) -> retargetedClassPortals.put(
                    team,
                    new BlockBox(
                            checkedWorld,
                            box.minimumX(),
                            box.maximumX(),
                            box.minimumY(),
                            box.maximumY(),
                            box.minimumZ(),
                            box.maximumZ())));
            Map<String, BossPortalAnchor> retargetedBossPortals =
                    new LinkedHashMap<>();
            bossPortals.forEach((id, anchor) -> retargetedBossPortals.put(
                    id,
                    new BossPortalAnchor(
                            anchor.id(),
                            checkedWorld,
                            anchor.x(),
                            anchor.y(),
                            anchor.z())));
            return new Snapshot(retargetedClassPortals, retargetedBossPortals, bossWorld);
        }
    }

    public enum BossWorldPosition {
        BOSS_SPAWN("boss-spawn"),
        PLAYER_SPAWN("player-spawn"),
        SPECTATOR_SPAWN("spectator-spawn"),
        ARENA_MINIMUM("arena.minimum"),
        ARENA_MAXIMUM("arena.maximum");

        private final String path;

        BossWorldPosition(String path) {
            this.path = path;
        }

        public String path() {
            return path;
        }
    }
}
