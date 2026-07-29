package me.jadehypixel.annihilation.lobby.hostedui;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;

import java.time.Clock;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Coalesces Hosted state changes and refreshes only affected open inventories.
 */
public final class HostedGameUiUpdateService
        implements Listener, AutoCloseable {
    private final HostedGuiSessionRegistry sessions;
    private final TickScheduler scheduler;
    private final Function<UUID, Player> playerLookup;
    private final Clock clock;
    private final Logger logger;
    private final Map<HostedGuiScope, PendingChange> pending =
            new LinkedHashMap<>();
    private boolean flushScheduled;

    public HostedGameUiUpdateService(
            HostedGuiSessionRegistry sessions,
            TickScheduler scheduler,
            Function<UUID, Player> playerLookup,
            Clock clock,
            Logger logger
    ) {
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.playerLookup = Objects.requireNonNull(
                playerLookup, "playerLookup");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void track(HostedGuiSession session) {
        requirePrimaryThread();
        sessions.register(session);
    }

    public synchronized void publish(HostedGameStateChange change) {
        HostedGameStateChange checked = Objects.requireNonNull(
                change, "change");
        pending.compute(
                checked.scope(),
                (scope, current) -> current == null
                        ? PendingChange.from(checked)
                        : current.merge(checked));
        if (flushScheduled) {
            return;
        }
        flushScheduled = true;
        scheduler.nextTick(this::flush);
    }

    public void refreshNow(UUID viewerId, long revision) {
        requirePrimaryThread();
        sessions.find(viewerId).ifPresent(session ->
                refresh(session, HostedGuiRefresh.full(revision), true));
    }

    public void removeScope(HostedGuiScope scope) {
        requirePrimaryThread();
        sessions.removeScope(scope);
    }

    public void refreshOpenDrafts() {
        requirePrimaryThread();
        sessions.sessions().stream()
                .filter(session -> session.scope().kind()
                        == HostedGuiScope.Kind.DRAFT)
                .forEach(session -> refresh(
                        session,
                        HostedGuiRefresh.full(
                                session.renderedRevision()),
                        true));
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        sessions.remove(
                event.getPlayer().getUniqueId(),
                event.getInventory());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    public synchronized void flush() {
        if (!scheduler.primaryThread()) {
            scheduler.nextTick(this::flush);
            return;
        }
        Map<HostedGuiScope, PendingChange> changes =
                new LinkedHashMap<>(pending);
        pending.clear();
        flushScheduled = false;

        Map<HostedGuiSession, PendingRefresh> refreshes =
                new IdentityHashMap<>();
        for (Map.Entry<HostedGuiScope, PendingChange> entry
                : changes.entrySet()) {
            HostedGameStateChange representative =
                    entry.getValue().representative(entry.getKey());
            for (HostedGuiSession session
                    : sessions.affected(representative)) {
                refreshes.compute(
                        session,
                        (ignored, current) -> current == null
                                ? PendingRefresh.from(entry.getValue())
                                : current.merge(entry.getValue()));
            }
        }
        refreshes.forEach((session, refresh) ->
                refresh(session, refresh.toRefresh(), false));
    }

    @Override
    public synchronized void close() {
        pending.clear();
        flushScheduled = false;
        sessions.clear();
    }

    private void refresh(
            HostedGuiSession session,
            HostedGuiRefresh refresh,
            boolean forced
    ) {
        Player player = playerLookup.apply(session.viewerId());
        Inventory openInventory = player == null
                ? null
                : player.getOpenInventory().getTopInventory();
        if (player == null
                || !player.isOnline()
                || !session.matches(openInventory)) {
            sessions.remove(session.viewerId());
            return;
        }
        try {
            session.bindInventory(openInventory);
            session.refresh(refresh, clock.instant());
            player.updateInventory();
        } catch (RuntimeException firstFailure) {
            logger.log(
                    Level.WARNING,
                    "Hosted GUI refresh failed: type="
                            + session.guiType()
                            + ", viewer=" + session.viewerId()
                            + ", scope=" + session.scope(),
                    firstFailure);
            if (forced || refresh.fullRefresh()) {
                return;
            }
            try {
                session.refresh(
                        HostedGuiRefresh.full(refresh.revision()),
                        clock.instant());
            } catch (RuntimeException secondFailure) {
                logger.log(
                        Level.SEVERE,
                        "Hosted GUI full refresh failed: type="
                                + session.guiType()
                                + ", viewer=" + session.viewerId()
                                + ", scope=" + session.scope(),
                        secondFailure);
            }
        }
    }

    private void requirePrimaryThread() {
        if (!scheduler.primaryThread()) {
            throw new IllegalStateException(
                    "Hosted inventory access requires the server thread");
        }
    }

    private record PendingChange(
            EnumSet<HostedGameStateChangeType> types,
            long revision
    ) {
        private static PendingChange from(
                HostedGameStateChange change
        ) {
            return new PendingChange(
                    EnumSet.of(change.type()), change.revision());
        }

        private PendingChange merge(HostedGameStateChange change) {
            EnumSet<HostedGameStateChangeType> merged =
                    EnumSet.copyOf(types);
            merged.add(change.type());
            return new PendingChange(
                    merged, Math.max(revision, change.revision()));
        }

        private HostedGameStateChange representative(
                HostedGuiScope scope
        ) {
            return new HostedGameStateChange(
                    scope,
                    types.iterator().next(),
                    revision,
                    java.util.Optional.empty(),
                    java.util.Optional.empty());
        }
    }

    private record PendingRefresh(
            EnumSet<HostedGameStateChangeType> types,
            long revision
    ) {
        private static PendingRefresh from(PendingChange change) {
            return new PendingRefresh(
                    EnumSet.copyOf(change.types()), change.revision());
        }

        private PendingRefresh merge(PendingChange change) {
            EnumSet<HostedGameStateChangeType> merged =
                    EnumSet.copyOf(types);
            merged.addAll(change.types());
            return new PendingRefresh(
                    merged, Math.max(revision, change.revision()));
        }

        private HostedGuiRefresh toRefresh() {
            return new HostedGuiRefresh(types, revision, false);
        }
    }

    public interface TickScheduler {
        void nextTick(Runnable action);

        boolean primaryThread();
    }
}
