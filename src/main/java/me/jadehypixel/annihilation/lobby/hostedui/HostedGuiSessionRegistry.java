package me.jadehypixel.annihilation.lobby.hostedui;

import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Bounded index of currently open Hosted GUI sessions. */
public final class HostedGuiSessionRegistry {
    private final Map<UUID, HostedGuiSession> byViewer =
            new LinkedHashMap<>();

    public synchronized void register(HostedGuiSession session) {
        HostedGuiSession checked = Objects.requireNonNull(
                session, "session");
        byViewer.put(checked.viewerId(), checked);
    }

    public synchronized Optional<HostedGuiSession> find(UUID viewerId) {
        return Optional.ofNullable(byViewer.get(
                Objects.requireNonNull(viewerId, "viewerId")));
    }

    public synchronized void remove(
            UUID viewerId,
            Inventory inventory
    ) {
        HostedGuiSession session = byViewer.get(
                Objects.requireNonNull(viewerId, "viewerId"));
        if (session != null
                && session.inventory() == Objects.requireNonNull(
                inventory, "inventory")) {
            byViewer.remove(viewerId);
        }
    }

    public synchronized void remove(UUID viewerId) {
        byViewer.remove(Objects.requireNonNull(
                viewerId, "viewerId"));
    }

    public synchronized void removeScope(HostedGuiScope scope) {
        HostedGuiScope checked = Objects.requireNonNull(scope, "scope");
        byViewer.values().removeIf(session ->
                session.scope().equals(checked));
    }

    public synchronized List<HostedGuiSession> sessions() {
        return List.copyOf(byViewer.values());
    }

    public synchronized List<HostedGuiSession> affected(
            HostedGameStateChange change
    ) {
        HostedGameStateChange checked = Objects.requireNonNull(
                change, "change");
        List<HostedGuiSession> result = new ArrayList<>();
        for (HostedGuiSession session : byViewer.values()) {
            if (affects(session, checked)) {
                result.add(session);
            }
        }
        return List.copyOf(result);
    }

    public synchronized int size() {
        return byViewer.size();
    }

    public synchronized void clear() {
        byViewer.clear();
    }

    private static boolean affects(
            HostedGuiSession session,
            HostedGameStateChange change
    ) {
        if (session.scope().kind() == HostedGuiScope.Kind.BROWSER) {
            return change.scope().kind() != HostedGuiScope.Kind.DRAFT;
        }
        return session.scope().equals(change.scope());
    }
}
