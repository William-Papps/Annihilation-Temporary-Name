package me.jadehypixel.annihilation;

import dev.annihilation.anticheat.api.ActionLifetime;
import dev.annihilation.anticheat.api.ActionSource;
import dev.annihilation.anticheat.api.AnticheatIntegration;
import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.TeleportRequest;
import dev.annihilation.anticheat.api.VelocityRequest;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import java.time.Duration;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Publishes exact Bukkit movement mutations through the optional anticheat service. The bridge has
 * no dependency on an anticheat implementation at runtime and never changes gameplay behavior.
 */
final class AnticheatCompatibilityBridge implements Listener {
    private static final ActionLifetime TELEPORT_LIFETIME = new ActionLifetime(Duration.ofSeconds(2));
    private static final ActionLifetime VELOCITY_LIFETIME = new ActionLifetime(Duration.ofMillis(750));
    private final JavaPlugin plugin;
    private final Function<Player, String> classResolver;
    private final Supplier<String> matchId;

    AnticheatCompatibilityBridge(JavaPlugin plugin, Function<Player, String> classResolver,
                                 Supplier<String> matchId) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.classResolver = Objects.requireNonNull(classResolver, "classResolver");
        this.matchId = Objects.requireNonNull(matchId, "matchId");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        AnticheatIntegration integration = integration();
        Location destination = event.getTo();
        if (integration == null || destination.getWorld() == null) return;
        Player player = event.getPlayer();
        integration.recordTeleport(new TeleportRequest(key(player),
                source(player, "teleport_" + event.getCause().name().toLowerCase(java.util.Locale.ROOT)),
                TELEPORT_LIFETIME, new WorldPosition(new WorldKey(destination.getWorld().getKey().toString()),
                destination.getX(), destination.getY(), destination.getZ(), destination.getYaw(),
                destination.getPitch()), 0.05D));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVelocity(PlayerVelocityEvent event) {
        AnticheatIntegration integration = integration();
        if (integration == null) return;
        Player player = event.getPlayer();
        var vector = event.getVelocity();
        integration.recordVelocity(new VelocityRequest(key(player), source(player, "server_velocity"),
                VELOCITY_LIFETIME, new MotionVector(vector.getX(), vector.getY(), vector.getZ()), false));
    }

    private AnticheatIntegration integration() {
        return plugin.getServer().getServicesManager().load(AnticheatIntegration.class);
    }

    private ActionSource source(Player player, String mechanic) {
        String classId = classResolver.apply(player).replaceAll("[^a-zA-Z0-9_.-]", "_");
        return new ActionSource(plugin.getName(), classId + "_" + mechanic, matchId.get());
    }

    private static PlayerKey key(Player player) {
        return new PlayerKey(player.getUniqueId());
    }
}
