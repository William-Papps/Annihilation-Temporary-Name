package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;
import me.jadehypixel.annihilation.team.TeamId;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Typed active-map and lobby world settings built from the validated configuration bundle. */
public record MapConfigurationSettings(
        GameMapDefinition activeMap,
        String templateResource,
        String lobbyWorld,
        String votingWorld,
        List<MapPoint> lobbySpawns,
        MapPoint votingSpawn,
        MapPoint bossArenaSpawn,
        MapPortalDefinition bossPortal) {

    public MapConfigurationSettings {
        Objects.requireNonNull(activeMap, "activeMap");
        templateResource = requireText(templateResource, "templateResource");
        lobbyWorld = WorldTemplateInstaller.validateWorldName(lobbyWorld);
        votingWorld = WorldTemplateInstaller.validateWorldName(votingWorld);
        lobbySpawns = List.copyOf(lobbySpawns);
        if (lobbySpawns.isEmpty()) {
            throw new IllegalArgumentException("At least one lobby spawn is required");
        }
        Objects.requireNonNull(votingSpawn, "votingSpawn");
        Objects.requireNonNull(bossArenaSpawn, "bossArenaSpawn");
        Objects.requireNonNull(bossPortal, "bossPortal");
    }

    public static MapConfigurationSettings from(ConfigurationSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        ConfigurationDocument registry = snapshot.require("maps.yml");
        String mapId = registry.text("default-map");
        String mapFile = registry.text("maps." + mapId + ".file");
        ConfigurationDocument map = snapshot.require(mapFile);
        ConfigurationDocument lobby = snapshot.require("lobby.yml");

        GameMapDefinition definition = mapDefinition(map);

        List<MapPoint> lobbySpawns = new ArrayList<>();
        for (Object value : lobby.list("spawns.lobby")) {
            lobbySpawns.add(pointMap(value, "lobby.yml:spawns.lobby"));
        }
        return new MapConfigurationSettings(
                definition,
                map.text("world.template"),
                lobby.text("worlds.lobby"),
                lobby.text("worlds.voting"),
                lobbySpawns,
                point(lobby, "spawns.voting"),
                point(map, "points.boss-arena-spawn"),
                portal(map, "points.boss-portal"));
    }

    public MapConfigurationSettings inActiveWorld(String runtimeWorldName) {
        return new MapConfigurationSettings(
                activeMap.inWorld(runtimeWorldName),
                templateResource,
                lobbyWorld,
                votingWorld,
                lobbySpawns,
                votingSpawn,
                bossArenaSpawn,
                bossPortal);
    }

    public static GameMapDefinition mapDefinition(ConfigurationDocument map) {
        Objects.requireNonNull(map, "map");
        MapPoint center = point(map, "center");
        int minimumX = integer(map, "bounds.minimum.x");
        int maximumX = integer(map, "bounds.maximum.x");
        int minimumZ = integer(map, "bounds.minimum.z");
        int maximumZ = integer(map, "bounds.maximum.z");
        List<TeamMapDefinition> teams = teams(map);
        return new GameMapDefinition(
                map.text("id"),
                map.text("display-name"),
                map.text("world.name"),
                center,
                List.of(MapRegion.verticalColumn(minimumX, maximumX, minimumZ, maximumZ)),
                protectedRegions(map),
                map.integer("maximum-build-y"),
                teams,
                List.of());
    }

    private static List<TeamMapDefinition> teams(ConfigurationDocument map) {
        Object value = map.value("teams").orElseThrow(() ->
                new IllegalArgumentException("Missing map teams"));
        if (!(value instanceof Map<?, ?> configured)) {
            throw new IllegalArgumentException("Map teams must be a section");
        }
        List<TeamMapDefinition> teams = new ArrayList<>();
        for (Object key : configured.keySet()) {
            String id = String.valueOf(key);
            TeamId team;
            try {
                team = TeamId.valueOf(id.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("Unknown map team " + id, exception);
            }
            String prefix = "teams." + id + ".";
            MapPoint spawn = point(map, prefix + "spawn");
            List<MapPoint> spawns = new ArrayList<>();
            spawns.add(spawn);
            map.value(prefix + "additional-spawns").ifPresent(configuredSpawns ->
                    spawns.addAll(pointList(
                            configuredSpawns,
                            map.spec().path() + ":" + prefix
                                    + "additional-spawns")));
            if (spawns.size() > 4) {
                throw new IllegalArgumentException(
                        map.spec().path() + ":" + prefix
                                + "additional-spawns may contain at most three points");
            }
            MapPoint defenderSpawn = point(map, prefix + "defender-spawn");
            MapPoint riftEnemyLanding = point(map, prefix + "rift-enemy-landing");
            MapBlockPosition nexus = blockPoint(map, prefix + "nexus");
            String protection = prefix + "protection.";
            MapRegion region = new MapRegion(
                    integer(map, protection + "minimum.x"),
                    integer(map, protection + "maximum.x"),
                    integer(map, protection + "minimum.y"),
                    integer(map, protection + "maximum.y"),
                    integer(map, protection + "minimum.z"),
                    integer(map, protection + "maximum.z"));
            teams.add(new TeamMapDefinition(
                    team,
                    spawns,
                    defenderSpawn,
                    riftEnemyLanding,
                    nexus,
                    List.of(region)));
        }
        return teams;
    }

    private static List<MapRegion> protectedRegions(ConfigurationDocument map) {
        Object value = map.value("protected-regions").orElse(null);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof Map<?, ?> configured)) {
            throw new IllegalArgumentException(
                    map.spec().path() + ":protected-regions must be a section");
        }
        List<MapRegion> regions = new ArrayList<>();
        for (Object key : configured.keySet()) {
            String id = String.valueOf(key);
            String prefix = "protected-regions." + id + ".";
            regions.add(new MapRegion(
                    integer(map, prefix + "minimum.x"),
                    integer(map, prefix + "maximum.x"),
                    integer(map, prefix + "minimum.y"),
                    integer(map, prefix + "maximum.y"),
                    integer(map, prefix + "minimum.z"),
                    integer(map, prefix + "maximum.z")));
        }
        return regions;
    }

    private static MapPoint point(ConfigurationDocument document, String path) {
        return new MapPoint(
                document.decimal(path + ".x"),
                document.decimal(path + ".y"),
                document.decimal(path + ".z"));
    }

    private static MapBlockPosition blockPoint(ConfigurationDocument document, String path) {
        return new MapBlockPosition(
                integer(document, path + ".x"),
                integer(document, path + ".y"),
                integer(document, path + ".z"));
    }

    private static MapPortalDefinition portal(ConfigurationDocument document, String path) {
        String minimum = path + ".minimum.";
        String maximum = path + ".maximum.";
        return new MapPortalDefinition(
                new MapRegion(
                        integer(document, minimum + "x"),
                        integer(document, maximum + "x"),
                        integer(document, minimum + "y"),
                        integer(document, maximum + "y"),
                        integer(document, minimum + "z"),
                        integer(document, maximum + "z")),
                document.text(path + ".active-block"));
    }

    private static int integer(ConfigurationDocument document, String path) {
        return document.integer(path);
    }

    private static MapPoint pointMap(Object value, String context) {
        if (!(value instanceof Map<?, ?> point)) {
            throw new IllegalArgumentException(context + " entries must be coordinate sections");
        }
        return new MapPoint(number(point, "x", context), number(point, "y", context), number(point, "z", context));
    }

    private static List<MapPoint> pointList(Object value, String context) {
        if (!(value instanceof List<?> points)) {
            throw new IllegalArgumentException(context + " must be a list");
        }
        List<MapPoint> parsed = new ArrayList<>();
        for (int index = 0; index < points.size(); index++) {
            parsed.add(pointMap(points.get(index), context + "[" + index + "]"));
        }
        return parsed;
    }

    private static double number(Map<?, ?> values, String key, String context) {
        Object value = values.get(key);
        if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
            throw new IllegalArgumentException(context + "." + key + " must be a finite number");
        }
        return number.doubleValue();
    }

    private static String requireText(String value, String name) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty() || checked.startsWith("/") || checked.contains("..") || checked.contains("\\")) {
            throw new IllegalArgumentException(name + " must be a safe relative resource path");
        }
        return checked;
    }
}
