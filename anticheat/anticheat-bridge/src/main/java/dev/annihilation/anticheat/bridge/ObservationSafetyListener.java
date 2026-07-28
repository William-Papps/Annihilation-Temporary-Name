package dev.annihilation.anticheat.bridge;

import ac.grim.grimac.api.AbstractCheck;
import ac.grim.grimac.api.GrimAbstractAPI;
import ac.grim.grimac.api.GrimUser;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.integration.DefaultAnticheatIntegration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Defence in depth around the Grim subscriptions. Setbacks remain globally disabled, while
 * packet modification is enabled only for configured Reach and FastBreak prevention.
 */
final class ObservationSafetyListener implements Listener, AutoCloseable {
    static final String NO_SETBACK_PERMISSION = "grim.nosetback";
    static final String NO_PACKET_MODIFICATION_PERMISSION = "grim.nomodifypacket";
    static final String NO_PACKET_MODIFICATION_PREFIX = "grim.nomodifypacket.";
    private static final int MAXIMUM_GRIM_LOOKUP_ATTEMPTS = 20;
    private final JavaPlugin plugin;
    private final GrimAbstractAPI grim;
    private final DefaultAnticheatIntegration integration;
    private final Supplier<BridgeConfiguration> configuration;
    private final Map<UUID, PermissionAttachment> attachments = new HashMap<>();

    ObservationSafetyListener(
            JavaPlugin plugin,
            GrimAbstractAPI grim,
            DefaultAnticheatIntegration integration,
            Supplier<BridgeConfiguration> configuration) {
        this.plugin = plugin;
        this.grim = grim;
        this.integration = integration;
        this.configuration = configuration;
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
        // Fail safely until Grim has exposed its per-check collection.
        attachment.setPermission(NO_PACKET_MODIFICATION_PERMISSION, true);
        attachment.setPermission("grim.alerts", false);
        attachment.setPermission("grim.verbose", false);
        attachments.put(player.getUniqueId(), attachment);
        player.recalculatePermissions();
        plugin.getServer().getScheduler().runTask(
                plugin, () -> refreshGrimPermissions(player, 0));
    }

    private void refreshGrimPermissions(Player player, int attempt) {
        PermissionAttachment attachment = attachments.get(player.getUniqueId());
        if (!player.isOnline() || attachment == null) {
            return;
        }
        GrimUser user = grim.getGrimUser(player.getUniqueId());
        if (user == null) {
            if (attempt < MAXIMUM_GRIM_LOOKUP_ATTEMPTS) {
                plugin.getServer().getScheduler().runTaskLater(
                        plugin,
                        () -> refreshGrimPermissions(player, attempt + 1),
                        1L);
            } else {
                plugin.getLogger().warning("Grim user was unavailable for "
                        + player.getName() + "; packet prevention remains disabled safely.");
            }
            return;
        }

        BridgeConfiguration.PreventionSettings prevention =
                configuration.get().prevention();
        for (AbstractCheck check : user.getChecks()) {
            configurePacketPermission(attachment, check.getCheckName(), prevention);
            String alternative = check.getAlternativeName();
            if (alternative != null && !alternative.isBlank()) {
                configurePacketPermission(attachment, alternative, prevention);
            }
        }
        attachment.setPermission(NO_PACKET_MODIFICATION_PERMISSION, false);
        player.recalculatePermissions();
        user.runSafely(user::updatePermissions);
    }

    private static void configurePacketPermission(
            PermissionAttachment attachment,
            String checkName,
            BridgeConfiguration.PreventionSettings prevention) {
        String node = NO_PACKET_MODIFICATION_PREFIX
                + GrimPreventionPolicy.permissionId(checkName);
        attachment.setPermission(node,
                !GrimPreventionPolicy.allowsPacketModification(checkName, prevention));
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
