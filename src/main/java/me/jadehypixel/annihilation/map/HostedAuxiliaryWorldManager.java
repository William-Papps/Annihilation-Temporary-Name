package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.game.instance.GameCategory;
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
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Owns disposable per-game clones of Hosted support worlds.
 *
 * <p>Each manager snapshots one configured source world once per plugin
 * lifetime. Every Hosted game receives a separate clone, while the lobby or
 * boss source remains immutable.</p>
 */
public final class HostedAuxiliaryWorldManager implements AutoCloseable {
    private final JavaPlugin plugin;
    private final WorldRole role;
    private final String sourceWorldId;
    private final Path worldContainer;
    private final Supplier<Location> fallbackSpawn;
    private final Map<UUID, String> worldsByGame = new LinkedHashMap<>();
    private Path snapshotArchive;

    public HostedAuxiliaryWorldManager(
            JavaPlugin plugin,
            String sourceWorldId,
            Supplier<Location> fallbackSpawn
    ) {
        this(plugin, WorldRole.PREGAME_LOBBY, sourceWorldId,
                fallbackSpawn);
    }

    public HostedAuxiliaryWorldManager(
            JavaPlugin plugin,
            WorldRole role,
            String sourceWorldId,
            Supplier<Location> fallbackSpawn
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.role = Objects.requireNonNull(role, "role");
        this.sourceWorldId = WorldTemplateInstaller.validateWorldName(
                sourceWorldId);
        this.worldContainer = plugin.getServer().getWorldContainer()
                .toPath()
                .toAbsolutePath()
                .normalize();
        this.fallbackSpawn = Objects.requireNonNull(
                fallbackSpawn, "fallbackSpawn");
    }

    public synchronized World create(GameInstance game) {
        requireServerThread();
        GameInstance checked = Objects.requireNonNull(game, "game");
        if (checked.category() != GameCategory.HOSTED) {
            throw new IllegalArgumentException(
                    "Only Hosted games own a " + role.label + " clone");
        }
        String worldId = role.worldId(checked)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Hosted game is missing its " + role.label
                                + " world ID"));
        if (worldsByGame.containsKey(checked.id())) {
            throw new IllegalStateException(
                    "Hosted game already owns a " + role.label + " world");
        }
        if (Bukkit.getWorld(worldId) != null
                || Files.exists(resolveWorld(worldId))) {
            throw new IllegalStateException(
                    "Hosted " + role.label
                            + " world ID is already in use: " + worldId);
        }

        boolean installed = false;
        World loaded = null;
        try {
            Path archive = requireSnapshot();
            try (InputStream input = Files.newInputStream(archive)) {
                WorldTemplateInstaller.InstallResult result =
                        WorldTemplateInstaller.install(
                                input, worldContainer, worldId);
                if (result
                        != WorldTemplateInstaller.InstallResult.INSTALLED) {
                    throw new IllegalStateException(
                            "Hosted " + role.label
                                    + " unexpectedly existed: " + worldId);
                }
            }
            installed = true;
            loaded = plugin.getServer().createWorld(
                    new WorldCreator(worldId).generateStructures(false));
            if (loaded == null) {
                throw new IllegalStateException(
                        "Paper could not load Hosted " + role.label
                                + " " + worldId);
            }
            loaded.setAutoSave(false);
            worldsByGame.put(checked.id(), worldId);
            return loaded;
        } catch (IOException | RuntimeException failure) {
            rollback(worldId, loaded, installed, failure);
            throw new HostedAuxiliaryWorldException(
                    "Could not create isolated Hosted " + role.label
                            + " " + worldId,
                    failure);
        }
    }

    public synchronized void destroy(UUID gameId) {
        requireServerThread();
        UUID checked = Objects.requireNonNull(gameId, "gameId");
        String worldId = worldsByGame.get(checked);
        if (worldId == null) {
            return;
        }
        World loaded = Bukkit.getWorld(worldId);
        if (loaded != null) {
            evacuate(loaded);
            if (!plugin.getServer().unloadWorld(loaded, false)) {
                throw new HostedAuxiliaryWorldException(
                        "Paper refused to unload Hosted " + role.label
                                + " " + worldId);
            }
        }
        delete(worldId);
        worldsByGame.remove(checked);
    }

    public synchronized Optional<String> find(UUID gameId) {
        return Optional.ofNullable(worldsByGame.get(
                Objects.requireNonNull(gameId, "gameId")));
    }

    public synchronized boolean sourceAvailable() {
        return Bukkit.getWorld(sourceWorldId) != null
                || Files.isRegularFile(
                resolveWorld(sourceWorldId).resolve("level.dat"));
    }

    @Override
    public synchronized void close() {
        requireServerThread();
        RuntimeException failure = null;
        for (UUID gameId : new ArrayList<>(worldsByGame.keySet())) {
            try {
                destroy(gameId);
            } catch (RuntimeException error) {
                failure = combine(failure, error);
            }
        }
        if (snapshotArchive != null) {
            try {
                Files.deleteIfExists(snapshotArchive);
                snapshotArchive = null;
            } catch (IOException error) {
                failure = combine(failure,
                        new HostedAuxiliaryWorldException(
                                "Could not delete the Hosted " + role.label
                                        + " snapshot",
                                error));
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    public static String worldIdFor(UUID gameId) {
        return worldIdFor("anni_lobby_", gameId);
    }

    public static String bossWorldIdFor(UUID gameId) {
        return worldIdFor("anni_boss_", gameId);
    }

    private static String worldIdFor(String prefix, UUID gameId) {
        String gamePart = Objects.requireNonNull(gameId, "gameId")
                .toString()
                .replace("-", "")
                .substring(0, 12);
        return WorldTemplateInstaller.validateWorldName(
                prefix + gamePart);
    }

    private Path requireSnapshot() throws IOException {
        if (snapshotArchive != null
                && Files.isRegularFile(snapshotArchive)) {
            return snapshotArchive;
        }
        World source = Bukkit.getWorld(sourceWorldId);
        if (source == null) {
            throw new IllegalStateException(
                    "Configured Hosted " + role.label
                            + " source is not loaded: "
                            + sourceWorldId);
        }
        source.save();
        Path cache = plugin.getDataFolder().toPath()
                .resolve("runtime")
                .toAbsolutePath()
                .normalize();
        Files.createDirectories(cache);
        Path archive = Files.createTempFile(
                cache, "hosted-" + role.filePart + "-", ".zip");
        try {
            WorldTemplatePackager.packageWorld(
                    source.getWorldFolder().toPath(), archive);
            snapshotArchive = archive;
            return archive;
        } catch (IOException | RuntimeException failure) {
            Files.deleteIfExists(archive);
            throw failure;
        }
    }

    private void evacuate(World world) {
        List<Player> players = List.copyOf(world.getPlayers());
        if (players.isEmpty()) {
            return;
        }
        Location fallback = Objects.requireNonNull(
                fallbackSpawn.get(), "fallbackSpawn returned null").clone();
        if (fallback.getWorld() == null
                || fallback.getWorld().equals(world)) {
            throw new HostedAuxiliaryWorldException(
                    "Safe fallback spawn is unavailable for "
                            + world.getName());
        }
        for (Player player : players) {
            if (!player.teleport(fallback.clone())) {
                throw new HostedAuxiliaryWorldException(
                        "Could not evacuate " + player.getName()
                                + " from " + world.getName());
            }
        }
    }

    private void rollback(
            String worldId,
            World loaded,
            boolean installed,
            Exception failure
    ) {
        boolean safeToDelete = loaded == null;
        if (loaded != null) {
            try {
                safeToDelete = plugin.getServer().unloadWorld(
                        loaded, false);
            } catch (RuntimeException cleanupFailure) {
                safeToDelete = false;
                failure.addSuppressed(cleanupFailure);
            }
        }
        if (installed && safeToDelete) {
            try {
                delete(worldId);
            } catch (RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
        }
    }

    private void delete(String worldId) {
        if (Bukkit.getWorld(worldId) != null) {
            throw new HostedAuxiliaryWorldException(
                    "Refusing to delete loaded Hosted " + role.label
                            + " " + worldId);
        }
        try {
            WorldTemplateInstaller.deleteInstalledWorld(
                    worldContainer, worldId);
        } catch (IOException error) {
            throw new HostedAuxiliaryWorldException(
                    "Could not delete Hosted " + role.label
                            + " " + worldId, error);
        }
    }

    private Path resolveWorld(String worldId) {
        Path resolved = worldContainer.resolve(worldId).normalize();
        if (!resolved.startsWith(worldContainer)
                || resolved.equals(worldContainer)) {
            throw new IllegalArgumentException(
                    "Hosted support-world path escapes the world container");
        }
        return resolved;
    }

    private void requireServerThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException(
                    "Hosted support-world lifecycle requires the server thread");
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

    public enum WorldRole {
        PREGAME_LOBBY("pregame lobby", "lobby") {
            @Override
            Optional<String> worldId(GameInstance game) {
                return game.stagingWorldId();
            }
        },
        BOSS_ARENA("boss arena", "boss") {
            @Override
            Optional<String> worldId(GameInstance game) {
                return game.bossWorldId();
            }
        };

        private final String label;
        private final String filePart;

        WorldRole(String label, String filePart) {
            this.label = label;
            this.filePart = filePart;
        }

        abstract Optional<String> worldId(GameInstance game);
    }

    public static final class HostedAuxiliaryWorldException
            extends RuntimeException {
        public HostedAuxiliaryWorldException(String message) {
            super(message);
        }

        public HostedAuxiliaryWorldException(
                String message,
                Throwable cause
        ) {
            super(message, cause);
        }
    }
}
