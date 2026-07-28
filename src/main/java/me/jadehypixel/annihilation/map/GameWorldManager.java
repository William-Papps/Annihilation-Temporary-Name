package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.game.instance.GameInstance;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Server-thread owner of disposable worlds cloned from immutable map archives.
 */
public final class GameWorldManager implements AutoCloseable {
    private final MapTemplateRegistry templates;
    private final Path worldContainer;
    private final ArchiveSource archives;
    private final WorldRuntime runtime;
    private final WorldValidator validator;
    private final Supplier<Location> fallbackSpawn;
    private final Map<UUID, ManagedWorld> worldsByGame = new LinkedHashMap<>();
    private final Map<String, UUID> gameByWorld = new LinkedHashMap<>();
    private final Set<String> pendingCleanup = new java.util.LinkedHashSet<>();

    public GameWorldManager(
            JavaPlugin plugin,
            MapTemplateRegistry templates,
            Supplier<Location> fallbackSpawn
    ) {
        JavaPlugin checkedPlugin = Objects.requireNonNull(plugin, "plugin");
        MapTemplateRepository repository = new MapTemplateRepository(checkedPlugin);
        this.templates = Objects.requireNonNull(templates, "templates");
        this.worldContainer = checkedPlugin.getServer().getWorldContainer()
                .toPath()
                .toAbsolutePath()
                .normalize();
        this.archives = resource -> repository.open(resource).input();
        this.runtime = new BukkitWorldRuntime(checkedPlugin);
        this.validator = GameMapBootstrap::validate;
        this.fallbackSpawn = Objects.requireNonNull(fallbackSpawn, "fallbackSpawn");
    }

    GameWorldManager(
            MapTemplateRegistry templates,
            Path worldContainer,
            ArchiveSource archives,
            WorldRuntime runtime,
            WorldValidator validator,
            Supplier<Location> fallbackSpawn
    ) {
        this.templates = Objects.requireNonNull(templates, "templates");
        this.worldContainer = Objects.requireNonNull(worldContainer, "worldContainer")
                .toAbsolutePath()
                .normalize();
        this.archives = Objects.requireNonNull(archives, "archives");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.validator = Objects.requireNonNull(validator, "validator");
        this.fallbackSpawn = Objects.requireNonNull(fallbackSpawn, "fallbackSpawn");
    }

    public synchronized World create(GameInstance game) {
        requireServerThread();
        GameInstance checkedGame = Objects.requireNonNull(game, "game");
        if (worldsByGame.containsKey(checkedGame.id())) {
            throw new IllegalStateException(
                    "Game already owns a world: " + checkedGame.id());
        }
        String worldId = WorldTemplateInstaller.validateWorldName(
                checkedGame.worldId());
        if (gameByWorld.containsKey(worldId)
                || runtime.loaded(worldId).isPresent()
                || Files.exists(resolveWorld(worldId))) {
            throw new IllegalStateException(
                    "Disposable world ID is already in use: " + worldId);
        }
        MapTemplate template = templates.requireAvailable(
                checkedGame.mapTemplateId());

        boolean installed = false;
        World loaded = null;
        try (InputStream archive = archives.open(template.archiveResource())) {
            WorldTemplateInstaller.InstallResult result =
                    WorldTemplateInstaller.install(archive, worldContainer, worldId);
            if (result != WorldTemplateInstaller.InstallResult.INSTALLED) {
                throw new IllegalStateException(
                        "Disposable world unexpectedly existed: " + worldId);
            }
            installed = true;
            loaded = runtime.load(worldId);
            if (loaded == null) {
                throw new IllegalStateException(
                        "Paper could not load disposable world " + worldId);
            }
            validator.validate(loaded, template.definitionForWorld(worldId));
            ManagedWorld managed = new ManagedWorld(
                    checkedGame.id(), worldId, template.id());
            worldsByGame.put(checkedGame.id(), managed);
            gameByWorld.put(worldId, checkedGame.id());
            return loaded;
        } catch (IOException | RuntimeException failure) {
            rollbackFailedCreation(worldId, loaded, installed, failure);
            throw new GameWorldException(
                    "Could not create world '" + worldId + "' from map '"
                            + template.id() + "'",
                    failure);
        }
    }

    public synchronized void destroy(UUID gameId) {
        requireServerThread();
        UUID checkedGameId = Objects.requireNonNull(gameId, "gameId");
        ManagedWorld managed = worldsByGame.get(checkedGameId);
        if (managed == null) {
            return;
        }
        destroy(managed);
        worldsByGame.remove(checkedGameId);
        gameByWorld.remove(managed.worldId());
        pendingCleanup.remove(managed.worldId());
    }

    public synchronized Optional<ManagedWorld> find(UUID gameId) {
        return Optional.ofNullable(worldsByGame.get(
                Objects.requireNonNull(gameId, "gameId")));
    }

    public synchronized Optional<ManagedWorld> findByWorld(String worldId) {
        UUID gameId = gameByWorld.get(Objects.requireNonNull(worldId, "worldId"));
        return gameId == null ? Optional.empty()
                : Optional.ofNullable(worldsByGame.get(gameId));
    }

    public synchronized List<ManagedWorld> worlds() {
        return List.copyOf(worldsByGame.values());
    }

    public synchronized int pendingCleanupCount() {
        return pendingCleanup.size();
    }

    @Override
    public synchronized void close() {
        requireServerThread();
        RuntimeException failure = null;
        for (ManagedWorld managed : new ArrayList<>(worldsByGame.values())) {
            try {
                destroy(managed.gameId());
            } catch (RuntimeException error) {
                failure = combine(failure, error);
            }
        }
        for (String worldId : new ArrayList<>(pendingCleanup)) {
            try {
                cleanupWorld(worldId);
                pendingCleanup.remove(worldId);
            } catch (RuntimeException error) {
                failure = combine(failure, error);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    public static String worldIdFor(String mapTemplateId, UUID gameId) {
        String mapPart = Objects.requireNonNull(mapTemplateId, "mapTemplateId")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9_-]", "_");
        if (mapPart.length() > 20) {
            mapPart = mapPart.substring(0, 20);
        }
        String gamePart = Objects.requireNonNull(gameId, "gameId")
                .toString()
                .replace("-", "")
                .substring(0, 12);
        return WorldTemplateInstaller.validateWorldName(
                "anni_" + mapPart + "_" + gamePart);
    }

    private void destroy(ManagedWorld managed) {
        Optional<World> loaded = runtime.loaded(managed.worldId());
        if (loaded.isPresent()) {
            evacuate(loaded.get());
            if (!runtime.unload(loaded.get())) {
                throw new GameWorldException(
                        "Paper refused to unload disposable world "
                                + managed.worldId());
            }
        }
        cleanupWorld(managed.worldId());
    }

    private void evacuate(World world) {
        List<? extends Player> players = List.copyOf(runtime.players(world));
        if (players.isEmpty()) {
            return;
        }
        Location fallback = Objects.requireNonNull(
                fallbackSpawn.get(), "fallbackSpawn returned null").clone();
        if (fallback.getWorld() == null || fallback.getWorld().equals(world)) {
            throw new GameWorldException(
                    "Safe fallback spawn is unavailable for " + world.getName());
        }
        for (Player player : players) {
            if (!runtime.teleport(player, fallback.clone())) {
                throw new GameWorldException(
                        "Could not evacuate " + player.getName()
                                + " from " + world.getName());
            }
        }
    }

    private void rollbackFailedCreation(
            String worldId,
            World loaded,
            boolean installed,
            Exception failure
    ) {
        boolean safeToDelete = loaded == null;
        if (loaded != null) {
            try {
                safeToDelete = runtime.unload(loaded);
                if (!safeToDelete) {
                    failure.addSuppressed(new IllegalStateException(
                            "Paper refused to unload failed world " + worldId));
                }
            } catch (RuntimeException cleanupFailure) {
                safeToDelete = false;
                failure.addSuppressed(cleanupFailure);
            }
        }
        if (installed && safeToDelete) {
            try {
                WorldTemplateInstaller.deleteInstalledWorld(worldContainer, worldId);
            } catch (IOException cleanupFailure) {
                pendingCleanup.add(worldId);
                failure.addSuppressed(cleanupFailure);
            }
        } else if (installed) {
            pendingCleanup.add(worldId);
        }
    }

    private void cleanupWorld(String worldId) {
        if (runtime.loaded(worldId).isPresent()) {
            throw new GameWorldException(
                    "Refusing to delete a loaded world " + worldId);
        }
        try {
            WorldTemplateInstaller.deleteInstalledWorld(worldContainer, worldId);
        } catch (IOException error) {
            pendingCleanup.add(worldId);
            throw new GameWorldException(
                    "Could not delete disposable world " + worldId, error);
        }
    }

    private Path resolveWorld(String worldId) {
        Path resolved = worldContainer.resolve(worldId).normalize();
        if (!resolved.startsWith(worldContainer) || resolved.equals(worldContainer)) {
            throw new IllegalArgumentException(
                    "World path escapes the server world container");
        }
        return resolved;
    }

    private void requireServerThread() {
        if (!runtime.isServerThread()) {
            throw new IllegalStateException(
                    "Game world lifecycle must run on the Paper server thread");
        }
    }

    private static RuntimeException combine(
            RuntimeException previous,
            RuntimeException next
    ) {
        if (previous == null) {
            return next;
        }
        previous.addSuppressed(next);
        return previous;
    }

    @FunctionalInterface
    interface ArchiveSource {
        InputStream open(String archiveResource) throws IOException;
    }

    interface WorldRuntime {
        boolean isServerThread();

        Optional<World> loaded(String worldId);

        World load(String worldId);

        List<? extends Player> players(World world);

        boolean teleport(Player player, Location destination);

        boolean unload(World world);
    }

    @FunctionalInterface
    interface WorldValidator {
        void validate(World world, GameMapDefinition definition);
    }

    private static final class BukkitWorldRuntime implements WorldRuntime {
        private final JavaPlugin plugin;

        private BukkitWorldRuntime(JavaPlugin plugin) {
            this.plugin = plugin;
        }

        @Override
        public boolean isServerThread() {
            return Bukkit.isPrimaryThread();
        }

        @Override
        public Optional<World> loaded(String worldId) {
            return Optional.ofNullable(plugin.getServer().getWorld(worldId));
        }

        @Override
        public World load(String worldId) {
            return plugin.getServer().createWorld(
                    new WorldCreator(worldId).generateStructures(false));
        }

        @Override
        public List<? extends Player> players(World world) {
            return world.getPlayers();
        }

        @Override
        public boolean teleport(Player player, Location destination) {
            return player.teleport(destination);
        }

        @Override
        public boolean unload(World world) {
            return plugin.getServer().unloadWorld(world, false);
        }
    }

    public record ManagedWorld(
            UUID gameId,
            String worldId,
            String mapTemplateId
    ) {
        public ManagedWorld {
            Objects.requireNonNull(gameId, "gameId");
            WorldTemplateInstaller.validateWorldName(worldId);
            Objects.requireNonNull(mapTemplateId, "mapTemplateId");
        }
    }

    public static final class GameWorldException extends RuntimeException {
        public GameWorldException(String message) {
            super(message);
        }

        public GameWorldException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
