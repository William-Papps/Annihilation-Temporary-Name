package me.jadehypixel.annihilation.map.workshop;

import me.jadehypixel.annihilation.config.ConfigurationManager;
import me.jadehypixel.annihilation.map.GameMapBootstrap;
import me.jadehypixel.annihilation.map.GameMapDefinition;
import me.jadehypixel.annihilation.map.GameMapYamlCodec;
import me.jadehypixel.annihilation.map.MapPoint;
import me.jadehypixel.annihilation.map.MapTemplateRepository;
import me.jadehypixel.annihilation.map.TeamMapDefinition;
import me.jadehypixel.annihilation.map.WorldTemplateInstaller;
import me.jadehypixel.annihilation.map.setup.MapSetupRules;
import me.jadehypixel.annihilation.map.setup.MapSetupTargetProvider;
import me.jadehypixel.annihilation.portal.MapFeatureStore;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * Owns isolated editable worlds and publication into the operator map registry.
 */
public final class MapWorkshopService
        implements MapSetupTargetProvider, Listener {
    private static final int MAXIMUM_DRAFTS = 32;
    private static final String DRAFT_ROOT = "map-workshops";

    private final JavaPlugin plugin;
    private final Supplier<Location> exitLocation;
    private final Path dataDirectory;
    private final Path worldContainer;
    private final MapTemplateRepository templates;
    private final MapPublicationFiles publicationFiles;
    private final Map<String, MapWorkshopDraft> drafts = new HashMap<>();
    private final Map<UUID, PlayerReturnState> returnStates = new HashMap<>();

    public MapWorkshopService(
            JavaPlugin plugin,
            ConfigurationManager configurations,
            Supplier<Location> exitLocation
    ) {
        this(
                plugin,
                configurations,
                exitLocation,
                plugin.getServer().getWorldContainer().toPath());
    }

    MapWorkshopService(
            JavaPlugin plugin,
            ConfigurationManager configurations,
            Supplier<Location> exitLocation,
            Path worldContainer
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        ConfigurationManager checkedConfigurations = Objects.requireNonNull(
                configurations, "configurations");
        this.exitLocation = Objects.requireNonNull(exitLocation, "exitLocation");
        dataDirectory = plugin.getDataFolder().toPath().toAbsolutePath().normalize();
        this.worldContainer = Objects.requireNonNull(
                worldContainer, "worldContainer")
                .toAbsolutePath()
                .normalize();
        templates = new MapTemplateRepository(plugin);
        publicationFiles = new MapPublicationFiles(
                plugin, checkedConfigurations);
        discoverDrafts();
    }

    public List<MapWorkshopDraft> drafts() {
        return drafts.values().stream()
                .sorted(Comparator.comparing(MapWorkshopDraft::id))
                .toList();
    }

    public boolean isWorkshopWorld(World world) {
        return world != null && drafts.values().stream()
                .anyMatch(draft -> draft.worldName().equals(world.getName()));
    }

    public Set<String> registeredMapIds() {
        return publicationFiles.registeredMapIds();
    }

    public MapWorkshopDraft createVoid(String draftId, int teamCount)
            throws IOException {
        String checkedId = validateId(draftId);
        if (teamCount != 2 && teamCount != 4) {
            throw new IllegalArgumentException("Team count must be 2 or 4");
        }
        requireDraftCapacity();
        Path definition = definitionPath(checkedId);
        Path worldFolder = worldFolder(checkedId);
        if (Files.exists(definition) || Files.exists(worldFolder)) {
            throw new IllegalArgumentException(
                    "Workshop draft already exists: " + checkedId);
        }

        YamlConfiguration yaml = voidDefinition(checkedId, teamCount);
        try {
            writeYamlAtomically(yaml, definition);
            MapWorkshopDraft draft = readDraft(definition);
            GameMapYamlCodec.load(definition);
            drafts.put(checkedId, draft);
            loadWorld(draft);
            return draft;
        } catch (IOException | RuntimeException exception) {
            cleanupFailedDraft(checkedId, definition, exception);
            throw exception;
        }
    }

    public MapWorkshopDraft cloneRegisteredMap(
            String sourceMapId,
            String draftId
    ) throws IOException {
        String checkedDraft = validateId(draftId);
        requireDraftCapacity();
        Path definition = definitionPath(checkedDraft);
        Path worldFolder = worldFolder(checkedDraft);
        if (Files.exists(definition) || Files.exists(worldFolder)) {
            throw new IllegalArgumentException(
                    "Workshop draft already exists: " + checkedDraft);
        }
        MapPublicationFiles.SourceMap source =
                publicationFiles.sourceMap(sourceMapId);
        try {
            installSourceWorld(source, checkedDraft);
            YamlConfiguration yaml = publicationFiles.sourceDefinition(source);
            convertToDraft(yaml, checkedDraft, source.displayName());
            writeYamlAtomically(yaml, definition);
            MapWorkshopDraft draft = readDraft(definition);
            GameMapYamlCodec.load(definition);
            drafts.put(checkedDraft, draft);
            loadWorld(draft);
            return draft;
        } catch (IOException | RuntimeException exception) {
            cleanupFailedDraft(checkedDraft, definition, exception);
            throw exception;
        }
    }

    public MapWorkshopDraft copyRegisteredMapIntoDraft(
            String sourceMapId,
            String draftId
    ) throws IOException {
        MapWorkshopDraft draft = requireDraft(draftId);
        MapPublicationFiles.SourceMap source =
                publicationFiles.sourceMap(sourceMapId);
        evacuateAndUnload(draft);
        WorldTemplateInstaller.deleteInstalledWorld(
                worldContainer, draft.worldName());
        installSourceWorld(source, draft.id());
        YamlConfiguration yaml = publicationFiles.sourceDefinition(source);
        convertToDraft(yaml, draft.id(), source.displayName());
        writeYamlAtomically(yaml, draft.definitionFile());
        MapWorkshopDraft refreshed = readDraft(draft.definitionFile());
        drafts.put(refreshed.id(), refreshed);
        loadWorld(refreshed);
        return refreshed;
    }

    public void enter(Player player, String draftId) {
        Player checked = Objects.requireNonNull(player, "player");
        MapWorkshopDraft draft = requireDraft(draftId);
        GameMapDefinition definition = definition(draft).orElseThrow(() ->
                new IllegalStateException("Workshop definition is invalid"));
        World world = loadWorld(draft);
        if (!isWorkshopWorld(checked.getWorld())) {
            returnStates.putIfAbsent(
                    checked.getUniqueId(),
                    PlayerReturnState.capture(checked));
        }
        Location destination = location(world, definition.center());
        destination.setY(Math.max(destination.getY(), 64.0D));
        checked.teleport(destination);
        checked.setGameMode(GameMode.CREATIVE);
        checked.setAllowFlight(true);
        checked.setFlying(true);
    }

    public void leave(Player player) {
        Player checked = Objects.requireNonNull(player, "player");
        PlayerReturnState state = returnStates.remove(checked.getUniqueId());
        if (state == null) {
            checked.teleport(exitLocation.get().clone());
            checked.setGameMode(GameMode.SURVIVAL);
            checked.setAllowFlight(true);
            checked.setFlying(false);
            return;
        }
        state.restore(checked);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (returnStates.containsKey(event.getPlayer().getUniqueId())) {
            leave(event.getPlayer());
        }
    }

    public void close() {
        for (UUID playerId : List.copyOf(returnStates.keySet())) {
            Player player = plugin.getServer().getPlayer(playerId);
            if (player != null) {
                leave(player);
            } else {
                returnStates.remove(playerId);
            }
        }
    }

    public PublicationPlan preparePublication(
            String draftId,
            String targetMapId,
            String displayName
    ) {
        MapWorkshopDraft draft = requireDraft(draftId);
        String target = validateId(targetMapId);
        String checkedDisplay = requireDisplayName(displayName);
        World world = loadWorld(draft);
        GameMapDefinition definition = definition(draft).orElseThrow(() ->
                new IllegalStateException("Workshop definition is invalid"));
        validateForPublication(world, definition);
        world.save();
        evacuateAndUnload(draft);
        return new PublicationPlan(
                draft,
                target,
                checkedDisplay,
                worldContainer.resolve(draft.worldName()).normalize());
    }

    /**
     * Filesystem-only publication stage. Safe to run off the server thread.
     */
    public MapPublicationFiles.PublicationWrite writePublication(
            PublicationPlan plan
    )
            throws IOException {
        return publicationFiles.write(plan);
    }

    public void rollbackPublication(
            MapPublicationFiles.PublicationWrite write
    ) throws IOException {
        publicationFiles.rollback(write);
    }

    public void reopenAfterPublication(PublicationPlan plan) {
        loadWorld(Objects.requireNonNull(plan, "plan").draft());
    }

    public MapPublicationFiles.ActivationWrite activateMap(String mapId)
            throws IOException {
        return publicationFiles.activate(mapId);
    }

    public void rollbackActivation(
            MapPublicationFiles.ActivationWrite write
    ) throws IOException {
        publicationFiles.rollback(write);
    }

    @Override
    public Optional<Target> target(World world) {
        if (world == null) {
            return Optional.empty();
        }
        return drafts.values().stream()
                .filter(draft -> draft.worldName().equals(world.getName()))
                .findFirst()
                .map(draft -> new Target(
                        draft.id(),
                        draft.displayName(),
                        draft.relativeDefinitionFile()));
    }

    @Override
    public Optional<Target> target(String id) {
        String checked = validateId(id);
        MapWorkshopDraft draft = drafts.get(checked);
        if (draft == null) {
            return Optional.empty();
        }
        return Optional.of(new Target(
                draft.id(),
                draft.displayName(),
                draft.relativeDefinitionFile()));
    }

    @Override
    public Optional<GameMapDefinition> definition(World world) {
        if (world == null) {
            return Optional.empty();
        }
        return drafts.values().stream()
                .filter(draft -> draft.worldName().equals(world.getName()))
                .findFirst()
                .flatMap(this::definition);
    }

    @Override
    public void afterAnchorSaved(Target target) {
        Path path = resolveDataFile(target.relativeMapFile());
        try {
            MapWorkshopDraft refreshed = readDraft(path);
            drafts.put(refreshed.id(), refreshed);
        } catch (IOException | RuntimeException exception) {
            plugin.getLogger().log(
                    Level.WARNING,
                    "Could not refresh workshop draft " + target.id(),
                    exception);
        }
    }

    private Optional<GameMapDefinition> definition(MapWorkshopDraft draft) {
        try {
            return Optional.of(GameMapYamlCodec.load(draft.definitionFile()));
        } catch (IOException | RuntimeException exception) {
            plugin.getLogger().log(
                    Level.WARNING,
                    "Invalid workshop definition " + draft.id(),
                    exception);
            return Optional.empty();
        }
    }

    private void validateForPublication(
            World world,
            GameMapDefinition definition
    ) {
        GameMapBootstrap.validate(world, definition);
        for (TeamMapDefinition team : definition.teams().values()) {
            for (int index = 0; index < team.spawns().size(); index++) {
                MapPoint spawn = team.spawns().get(index);
                requireInside(
                        definition,
                        spawn,
                        team.team() + " spawn " + (index + 1));
                requireSafe(
                        world,
                        spawn,
                        team.team() + " spawn " + (index + 1));
            }
            requireInside(
                    definition,
                    team.defenderSpawn(),
                    team.team() + " Defender spawn");
            requireInside(
                    definition,
                    team.riftEnemyLanding(),
                    team.team() + " Rift landing");
            if (!definition.containsPlayable(
                    team.nexus().x(), team.nexus().y(), team.nexus().z())) {
                throw new IllegalStateException(
                        team.team() + " Nexus is outside the playable bounds");
            }
            requireSafe(
                    world,
                    team.defenderSpawn(),
                    team.team() + " Defender spawn");
            requireSafe(
                    world,
                    team.riftEnemyLanding(),
                    team.team() + " Rift landing");
        }
    }

    private static void requireInside(
            GameMapDefinition definition,
            MapPoint point,
            String name
    ) {
        if (!definition.containsPlayable(
                (int) Math.floor(point.x()),
                (int) Math.floor(point.y()),
                (int) Math.floor(point.z()))) {
            throw new IllegalStateException(name + " is outside the playable bounds");
        }
    }

    private static void requireSafe(World world, MapPoint point, String name) {
        if (!MapSetupRules.isSafeStandingLocation(location(world, point))) {
            throw new IllegalStateException(
                    name + " does not have solid floor and two clear body blocks");
        }
    }

    private void discoverDrafts() {
        Path root = dataDirectory.resolve(DRAFT_ROOT);
        if (!Files.isDirectory(root)) {
            return;
        }
        try (Stream<Path> paths = Files.list(root)) {
            paths.filter(Files::isDirectory)
                    .limit(MAXIMUM_DRAFTS + 1L)
                    .map(path -> path.resolve("map.yml"))
                    .filter(Files::isRegularFile)
                    .forEach(path -> {
                        try {
                            MapWorkshopDraft draft = readDraft(path);
                            GameMapYamlCodec.load(path);
                            drafts.put(draft.id(), draft);
                        } catch (IOException | RuntimeException exception) {
                            plugin.getLogger().log(
                                    Level.WARNING,
                                    "Ignoring invalid map workshop at " + path,
                                    exception);
                        }
                    });
        } catch (IOException exception) {
            plugin.getLogger().log(
                    Level.WARNING, "Could not scan map workshops", exception);
        }
    }

    private void cleanupFailedDraft(
            String draftId,
            Path definition,
            Exception original
    ) {
        drafts.remove(draftId);
        World loaded = plugin.getServer().getWorld(workshopWorldName(draftId));
        if (loaded != null && !plugin.getServer().unloadWorld(loaded, false)) {
            original.addSuppressed(new IOException(
                    "Could not unload failed workshop world " + loaded.getName()));
            return;
        }
        try {
            WorldTemplateInstaller.deleteInstalledWorld(
                    worldContainer, workshopWorldName(draftId));
            Files.deleteIfExists(definition);
            Path draftDirectory = definition.getParent();
            if (draftDirectory != null && Files.isDirectory(draftDirectory)) {
                try (Stream<Path> contents = Files.list(draftDirectory)) {
                    if (contents.findAny().isEmpty()) {
                        Files.deleteIfExists(draftDirectory);
                    }
                }
            }
        } catch (IOException cleanupFailure) {
            original.addSuppressed(cleanupFailure);
        }
    }

    private MapWorkshopDraft readDraft(Path definition) throws IOException {
        YamlConfiguration yaml = loadYaml(definition);
        String id = validateId(requireText(yaml, "id"));
        String worldName = workshopWorldName(id);
        String configuredWorld = requireText(yaml, "world.name");
        if (!worldName.equals(configuredWorld)) {
            throw new IllegalArgumentException(
                    "Workshop world name must be " + worldName);
        }
        Path relative = dataDirectory.relativize(
                definition.toAbsolutePath().normalize());
        return new MapWorkshopDraft(
                id,
                requireText(yaml, "display-name"),
                worldName,
                definition,
                relative.toString().replace('\\', '/'));
    }

    private void installSourceWorld(
            MapPublicationFiles.SourceMap source,
            String draftId
    )
            throws IOException {
        try (MapTemplateRepository.TemplateSource template =
                templates.open(source.templatePath())) {
            WorldTemplateInstaller.install(
                    template.input(), worldContainer, workshopWorldName(draftId));
        }
    }

    private World loadWorld(MapWorkshopDraft draft) {
        World loaded = plugin.getServer().getWorld(draft.worldName());
        if (loaded != null) {
            return loaded;
        }
        World created = plugin.getServer().createWorld(
                new WorldCreator(draft.worldName())
                        .generator(new VoidMapChunkGenerator())
                        .generateStructures(false));
        if (created == null) {
            throw new IllegalStateException(
                    "Could not load workshop world " + draft.worldName());
        }
        configureWorkshopWorld(created);
        return created;
    }

    private static void configureWorkshopWorld(World world) {
        world.setAutoSave(true);
        world.setStorm(false);
        world.setThundering(false);
        world.setTime(6000L);
    }

    private void evacuateAndUnload(MapWorkshopDraft draft) {
        World world = plugin.getServer().getWorld(draft.worldName());
        if (world == null) {
            return;
        }
        Location exit = exitLocation.get().clone();
        for (Player player : List.copyOf(world.getPlayers())) {
            player.teleport(exit);
        }
        if (!plugin.getServer().unloadWorld(world, true)) {
            throw new IllegalStateException(
                    "Could not unload workshop world " + draft.worldName());
        }
    }

    private MapWorkshopDraft requireDraft(String draftId) {
        String checked = validateId(draftId);
        MapWorkshopDraft draft = drafts.get(checked);
        if (draft == null) {
            throw new IllegalArgumentException(
                    "Unknown workshop draft: " + checked);
        }
        return draft;
    }

    private void requireDraftCapacity() {
        if (drafts.size() >= MAXIMUM_DRAFTS) {
            throw new IllegalStateException(
                    "The workshop limit of " + MAXIMUM_DRAFTS + " drafts is reached");
        }
    }

    private Path definitionPath(String draftId) {
        return resolveDataFile(DRAFT_ROOT + "/" + draftId + "/map.yml");
    }

    private Path worldFolder(String draftId) {
        Path target = worldContainer.resolve(workshopWorldName(draftId)).normalize();
        if (!target.startsWith(worldContainer)) {
            throw new IllegalArgumentException(
                    "Workshop world escapes the world container");
        }
        return target;
    }

    private Path resolveDataFile(String relative) {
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

    private static YamlConfiguration voidDefinition(String id, int teamCount) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("config-version", 1);
        yaml.set("id", id);
        yaml.set("display-name", "Workshop " + id);
        yaml.set("world.name", workshopWorldName(id));
        yaml.set("world.template", "workshop:void");
        setPoint(yaml, "center", 0.5D, 64.0D, 0.5D);
        yaml.set("bounds.minimum.x", -256);
        yaml.set("bounds.minimum.z", -256);
        yaml.set("bounds.maximum.x", 255);
        yaml.set("bounds.maximum.z", 255);
        yaml.set("maximum-build-y", 255);
        List<TeamId> teams = teamCount == 2
                ? List.of(TeamId.RED, TeamId.BLUE)
                : List.copyOf(EnumSet.allOf(TeamId.class));
        Map<TeamId, int[]> anchors = Map.of(
                TeamId.RED, new int[] {-32, 0},
                TeamId.BLUE, new int[] {32, 0},
                TeamId.YELLOW, new int[] {0, -32},
                TeamId.GREEN, new int[] {0, 32});
        for (TeamId team : teams) {
            int[] anchor = anchors.get(team);
            String prefix = "teams."
                    + team.name().toLowerCase(Locale.ROOT)
                    + ".";
            setPoint(yaml, prefix + "spawn", anchor[0] + 0.5D, 65.0D,
                    anchor[1] + 0.5D);
            setPoint(yaml, prefix + "defender-spawn", anchor[0] + 0.5D,
                    65.0D, anchor[1] + 0.5D);
            setPoint(yaml, prefix + "rift-enemy-landing", anchor[0] + 0.5D,
                    65.0D, anchor[1] + 0.5D);
            setPoint(yaml, prefix + "nexus", anchor[0], 64, anchor[1]);
            yaml.set(prefix + "protection.minimum.x", anchor[0] - 16);
            yaml.set(prefix + "protection.minimum.y", -64);
            yaml.set(prefix + "protection.minimum.z", anchor[1] - 16);
            yaml.set(prefix + "protection.maximum.x", anchor[0] + 16);
            yaml.set(prefix + "protection.maximum.y", 320);
            yaml.set(prefix + "protection.maximum.z", anchor[1] + 16);
        }
        setPoint(yaml, "points.boss-arena-spawn", 0.5D, 65.0D, 0.5D);
        setPoint(yaml, "points.boss-portal.minimum", -1, 64, -1);
        setPoint(yaml, "points.boss-portal.maximum", 1, 64, 1);
        yaml.set("points.boss-portal.active-block",
                "minecraft:purple_stained_glass");
        yaml.set("workshop.kind", "void");
        return yaml;
    }

    private static void convertToDraft(
            YamlConfiguration yaml,
            String draftId,
            String sourceDisplayName
    ) {
        String worldName = workshopWorldName(draftId);
        yaml.set("id", draftId);
        yaml.set("display-name", "Workshop " + draftId
                + " (copy of " + sourceDisplayName + ")");
        yaml.set("world.name", worldName);
        yaml.set("world.template", "workshop:copy");
        yaml.set("workshop.kind", "copy");
        MapFeatureStore.retargetArenaWorld(yaml, worldName);
    }

    private static void setPoint(
            YamlConfiguration yaml,
            String path,
            double x,
            double y,
            double z
    ) {
        yaml.set(path + ".x", x);
        yaml.set(path + ".y", y);
        yaml.set(path + ".z", z);
    }

    private static String requireText(YamlConfiguration yaml, String path) {
        String value = yaml.getString(path);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing workshop value " + path);
        }
        return value;
    }

    static String validateId(String id) {
        String checked = Objects.requireNonNull(id, "id")
                .trim()
                .toLowerCase(Locale.ROOT);
        if (!checked.matches("[a-z0-9_-]{1,40}")) {
            throw new IllegalArgumentException(
                    "Map IDs use 1-40 lower-case letters, digits, '_' or '-'");
        }
        return checked;
    }

    static String requireDisplayName(String displayName) {
        String checked = Objects.requireNonNull(displayName, "displayName").trim();
        if (checked.isEmpty() || checked.length() > 80) {
            throw new IllegalArgumentException(
                    "Display name must contain 1-80 characters");
        }
        return checked;
    }

    private static String workshopWorldName(String id) {
        return "annihilation_workshop_" + validateId(id);
    }

    static String publishedWorldName(String id) {
        return "annihilation_" + validateId(id).replace('-', '_');
    }

    private static Location location(World world, MapPoint point) {
        return new Location(world, point.x(), point.y(), point.z());
    }

    private static YamlConfiguration loadYaml(Path path)
            throws IOException {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(path.toFile());
        } catch (InvalidConfigurationException exception) {
            throw new IOException("Invalid YAML in " + path, exception);
        }
        return yaml;
    }

    private static void writeYamlAtomically(
            YamlConfiguration yaml,
            Path target
    ) throws IOException {
        writeAtomically(
                target,
                yaml.saveToString().getBytes(StandardCharsets.UTF_8));
    }

    private static void writeAtomically(Path target, byte[] bytes)
            throws IOException {
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(
                target.getParent(), target.getFileName().toString(), ".tmp");
        try {
            Files.write(temporary, bytes);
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

    private record PlayerReturnState(
            Location location,
            GameMode gameMode,
            boolean allowFlight,
            boolean flying
    ) {
        private PlayerReturnState {
            location = Objects.requireNonNull(location, "location").clone();
            Objects.requireNonNull(gameMode, "gameMode");
        }

        private static PlayerReturnState capture(Player player) {
            return new PlayerReturnState(
                    player.getLocation(),
                    player.getGameMode(),
                    player.getAllowFlight(),
                    player.isFlying());
        }

        private void restore(Player player) {
            Location destination = location.clone();
            if (destination.getWorld() == null) {
                throw new IllegalStateException(
                        "Workshop return world is no longer loaded");
            }
            player.teleport(destination);
            player.setGameMode(gameMode);
            player.setAllowFlight(allowFlight);
            player.setFlying(allowFlight && flying);
        }
    }

    public record PublicationPlan(
            MapWorkshopDraft draft,
            String targetMapId,
            String displayName,
            Path worldDirectory
    ) {
        public PublicationPlan {
            Objects.requireNonNull(draft, "draft");
            targetMapId = validateId(targetMapId);
            displayName = requireDisplayName(displayName);
            worldDirectory = Objects.requireNonNull(
                    worldDirectory, "worldDirectory")
                    .toAbsolutePath()
                    .normalize();
        }
    }

}
