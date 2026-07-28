package dev.annihilation.anticheat.paper;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.observation.LifecycleObservation;
import dev.annihilation.anticheat.common.state.PlayerStateEngine;
import dev.annihilation.anticheat.common.uncertainty.TickHealthMonitor;
import java.util.Objects;
import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;

final class PaperLifecycleListener implements Listener {
    private final JavaPlugin plugin;
    private final PlayerStateEngine engine;
    private final TickHealthMonitor tickHealth;
    private final PlayerConnectionRegistry connections;
    private final Consumer<PlayerKey> sessionClosed;

    PaperLifecycleListener(JavaPlugin plugin, PlayerStateEngine engine, TickHealthMonitor tickHealth,
                           PlayerConnectionRegistry connections, Consumer<PlayerKey> sessionClosed) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.engine = Objects.requireNonNull(engine, "engine");
        this.tickHealth = Objects.requireNonNull(tickHealth, "tickHealth");
        this.connections = Objects.requireNonNull(connections, "connections");
        this.sessionClosed = Objects.requireNonNull(sessionClosed, "sessionClosed");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        PlayerKey key = key(player);
        engine.open(key);
        updateConnection(player);
        emit(key, LifecycleObservation.Kind.JOIN);
        scheduleStable(key);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.isCancelled()) {
            return;
        }
        connections.intendTeleport(event.getPlayer().getUniqueId(), position(event.getTo()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        updateConnection(player);
        emit(key(player), LifecycleObservation.Kind.WORLD_CHANGE);
        scheduleStable(key(player));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        connections.intendTeleport(event.getPlayer().getUniqueId(), position(event.getRespawnLocation()));
        updateConnection(event.getPlayer());
        emit(key(event.getPlayer()), LifecycleObservation.Kind.RESPAWN);
        scheduleStable(key(event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        emit(key(event.getPlayer()), LifecycleObservation.Kind.DEATH);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        PlayerKey key = key(event.getPlayer());
        emit(key, LifecycleObservation.Kind.DISCONNECT);
        engine.drain(key, Integer.MAX_VALUE);
        engine.close(key);
        connections.remove(event.getPlayer().getUniqueId());
        sessionClosed.accept(key);
    }

    private void scheduleStable(PlayerKey player) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            try {
                emit(player, LifecycleObservation.Kind.STABLE);
            } catch (IllegalStateException ignored) {
                // The player disconnected before the stabilization boundary.
            }
        }, 2L);
    }

    private void emit(PlayerKey player, LifecycleObservation.Kind kind) {
        long epoch = engine.epoch(player);
        long sequence = engine.nextSequence(player);
        engine.ingest(new LifecycleObservation(player, epoch, sequence, System.nanoTime(),
                tickHealth.snapshot().tick(), kind));
    }

    private void updateConnection(Player player) {
        connections.update(player.getUniqueId(), player.getEntityId(), world(player));
    }

    static PlayerKey key(Player player) {
        return new PlayerKey(player.getUniqueId());
    }

    static WorldKey world(Player player) {
        return new WorldKey(player.getWorld().getKey().toString());
    }

    static WorldPosition position(Location location) {
        return new WorldPosition(new WorldKey(location.getWorld().getKey().toString()),
                location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }
}
