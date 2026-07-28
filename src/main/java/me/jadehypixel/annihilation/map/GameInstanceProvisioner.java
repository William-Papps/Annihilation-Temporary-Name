package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import org.bukkit.World;

import java.util.Objects;
import java.util.UUID;

/**
 * Transaction boundary between the game registry and its disposable world.
 *
 * <p>A game becomes discoverable only after its world has been installed,
 * loaded and validated. Registration failure rolls the world back.</p>
 */
public final class GameInstanceProvisioner {
    private final GameInstanceManager games;
    private final GameWorldManager worlds;

    public GameInstanceProvisioner(
            GameInstanceManager games,
            GameWorldManager worlds
    ) {
        this.games = Objects.requireNonNull(games, "games");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
    }

    public World provision(GameInstance game) {
        GameInstance checkedGame = Objects.requireNonNull(game, "game");
        World world = worlds.create(checkedGame);
        try {
            games.register(checkedGame);
            return world;
        } catch (RuntimeException failure) {
            try {
                worlds.destroy(checkedGame.id());
            } catch (RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    /**
     * Removes the mutable world before releasing the registered game identity.
     * If world cleanup is unsafe, the game remains registered for a retry.
     */
    public void destroy(UUID gameId) {
        UUID checkedGameId = Objects.requireNonNull(gameId, "gameId");
        games.find(checkedGameId).ifPresent(GameInstance::close);
        worlds.destroy(checkedGameId);
        games.remove(checkedGameId);
    }
}
