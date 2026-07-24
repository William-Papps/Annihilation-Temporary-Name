package dev.annihilation.anticheat.bridge;

import ac.grim.grimac.api.GrimAbstractAPI;
import ac.grim.grimac.api.GrimUser;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.integration.DefaultAnticheatIntegration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Defence in depth around the cancellable Grim flag subscription. These permissions stop
 * check-owned packet cancellation and setbacks before a flag can be emitted.
 */
final class ObservationSafetyListener implements Listener, AutoCloseable {
    static final String NO_SETBACK_PERMISSION = "grim.nosetback";
    static final String NO_PACKET_MODIFICATION_PERMISSION = "grim.nomodifypacket";
    private final JavaPlugin plugin;
    private final GrimAbstractAPI grim;
    private final DefaultAnticheatIntegration integration;
    private final Map<UUID, PermissionAttachment> attachments = new HashMap<>();

    ObservationSafetyListener(JavaPlugin plugin, GrimAbstractAPI grim,
                              DefaultAnticheatIntegration integration) {
        this.plugin = plugin;
        this.grim = grim;
        this.integration = integration;
    }

    void protectOnlinePlayers() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            protect(player);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        protect(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        integration.clear(new PlayerKey(event.getPlayer().getUniqueId()));
        remove(event.getPlayer());
    }

    private void protect(Player player) {
        PermissionAttachment old = attachments.remove(player.getUniqueId());
        if (old != null) {
            player.removeAttachment(old);
        }
        PermissionAttachment attachment = player.addAttachment(plugin);
        attachment.setPermission(NO_SETBACK_PERMISSION, true);
        attachment.setPermission(NO_PACKET_MODIFICATION_PERMISSION, true);
        attachment.setPermission("grim.alerts", false);
        attachment.setPermission("grim.verbose", false);
        attachments.put(player.getUniqueId(), attachment);
        player.recalculatePermissions();
        plugin.getServer().getScheduler().runTask(plugin, () -> refreshGrimPermissions(player));
    }

    private void refreshGrimPermissions(Player player) {
        GrimUser user = grim.getGrimUser(player.getUniqueId());
        if (user != null) {
            user.runSafely(user::updatePermissions);
        }
    }

    private void remove(Player player) {
        PermissionAttachment attachment = attachments.remove(player.getUniqueId());
        if (attachment != null) {
            player.removeAttachment(attachment);
            player.recalculatePermissions();
        }
    }

    @Override
    public void close() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            remove(player);
        }
        attachments.clear();
    }
}
