package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

/** Vanilla-warmup class portal interception and short-lived selection context. */
public final class ClassPortalService implements Listener {
    private static final long DEBOUNCE_MILLIS = Duration.ofSeconds(2).toMillis();
    private final Plugin plugin;
    private final BooleanSupplier matchActive;
    private final Function<UUID, Optional<TeamId>> teamResolver;
    private final Function<TeamId, Location> teamSpawn;
    private final Consumer<Player> openSelector;
    private final Map<UUID, Long> debounceUntil = new HashMap<>();
    private final Map<UUID, Long> pendingSelectionUntil = new HashMap<>();
    private Map<TeamId, BlockBox> portals;

    public ClassPortalService(
            Plugin plugin,
            Map<TeamId, BlockBox> portals,
            BooleanSupplier matchActive,
            Function<UUID, Optional<TeamId>> teamResolver,
            Function<TeamId, Location> teamSpawn,
            Consumer<Player> openSelector
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.portals = Map.copyOf(portals);
        this.matchActive = Objects.requireNonNull(matchActive, "matchActive");
        this.teamResolver = Objects.requireNonNull(teamResolver, "teamResolver");
        this.teamSpawn = Objects.requireNonNull(teamSpawn, "teamSpawn");
        this.openSelector = Objects.requireNonNull(openSelector, "openSelector");
    }

    public void replacePortals(Map<TeamId, BlockBox> portals) {
        this.portals = Map.copyOf(portals);
    }

    public boolean willHandlePortal(Location location) {
        return matchActive.getAsBoolean()
                && portals.values().stream().anyMatch(
                portal -> portal.contains(location));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        if (event.getCause() != PlayerTeleportEvent.TeleportCause.NETHER_PORTAL
                || !matchActive.getAsBoolean()) {
            return;
        }
        Optional<TeamId> configuredOwner = portals.entrySet().stream()
                .filter(entry -> entry.getValue().contains(event.getFrom()))
                .map(Map.Entry::getKey)
                .findFirst();
        if (configuredOwner.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        Optional<TeamId> playerTeam = teamResolver.apply(player.getUniqueId());
        if (playerTeam.isEmpty() || playerTeam.get() != configuredOwner.get()) {
            player.sendActionBar(Component.text(
                    "Only that team can use this class portal.", NamedTextColor.RED));
            return;
        }
        long now = System.currentTimeMillis();
        if (debounceUntil.getOrDefault(player.getUniqueId(), 0L) > now) {
            return;
        }
        debounceUntil.put(player.getUniqueId(), now + DEBOUNCE_MILLIS);
        pendingSelectionUntil.put(player.getUniqueId(), now + 30_000L);
        player.teleport(teamSpawn.apply(playerTeam.get()),
                PlayerTeleportEvent.TeleportCause.PLUGIN);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && awaitingSelection(player.getUniqueId())) {
                openSelector.accept(player);
            }
        });
    }

    public boolean awaitingSelection(UUID playerId) {
        long until = pendingSelectionUntil.getOrDefault(playerId, 0L);
        if (until <= System.currentTimeMillis()) {
            pendingSelectionUntil.remove(playerId);
            return false;
        }
        return true;
    }

    public boolean consumeSelection(UUID playerId) {
        return pendingSelectionUntil.remove(playerId) != null;
    }

    public void clear() {
        debounceUntil.clear();
        pendingSelectionUntil.clear();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        debounceUntil.remove(id);
        pendingSelectionUntil.remove(id);
    }
}
