package me.jadehypixel.annihilation.presentation.playerlist;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Keeps each viewer's client-side TAB list inside one lobby or game scope.
 *
 * <p>This uses Paper's viewer-specific list/unlist API and does not hide
 * player entities in the world.</p>
 */
public final class PlayerListVisibilityService implements AutoCloseable {
    private final JavaPlugin plugin;
    private final Function<Player, PlayerListScope> scopeResolver;
    private BukkitTask pendingRefresh;

    public PlayerListVisibilityService(
            JavaPlugin plugin,
            Function<Player, PlayerListScope> scopeResolver
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.scopeResolver = Objects.requireNonNull(
                scopeResolver, "scopeResolver");
    }

    /** Coalesces any number of same-tick route changes into one TAB refresh. */
    public void requestRefresh() {
        requirePrimaryThread();
        if (pendingRefresh != null) {
            return;
        }
        pendingRefresh = Bukkit.getScheduler().runTask(plugin, () -> {
            pendingRefresh = null;
            refreshNow();
        });
    }

    public void refreshNow() {
        requirePrimaryThread();
        List<? extends Player> players =
                new ArrayList<>(Bukkit.getOnlinePlayers());
        for (Player viewer : players) {
            PlayerListScope viewerScope = scopeResolver.apply(viewer);
            for (Player target : players) {
                if (viewer.getUniqueId().equals(target.getUniqueId())) {
                    continue;
                }
                if (sameScope(
                        viewerScope, scopeResolver.apply(target))) {
                    viewer.listPlayer(target);
                } else {
                    viewer.unlistPlayer(target);
                }
            }
        }
    }

    static boolean sameScope(
            PlayerListScope viewer,
            PlayerListScope target
    ) {
        return Objects.requireNonNull(viewer, "viewer")
                .equals(Objects.requireNonNull(target, "target"));
    }

    private void requirePrimaryThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException(
                    "TAB visibility may only change on the Paper server thread");
        }
    }

    @Override
    public void close() {
        requirePrimaryThread();
        if (pendingRefresh != null) {
            pendingRefresh.cancel();
            pendingRefresh = null;
        }
        List<? extends Player> players =
                new ArrayList<>(Bukkit.getOnlinePlayers());
        for (Player viewer : players) {
            for (Player target : players) {
                if (!viewer.getUniqueId().equals(target.getUniqueId())) {
                    viewer.listPlayer(target);
                }
            }
        }
    }
}
