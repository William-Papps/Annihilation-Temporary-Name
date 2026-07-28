package me.jadehypixel.annihilation.game.routing;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Thread-safe source of explicit player contexts; Bukkit effects stay in adapters. */
public final class PlayerRoutingService {
    private final Map<UUID, PlayerRoute> routes = new LinkedHashMap<>();

    public synchronized void transition(UUID playerId, PlayerRoute route) {
        routes.put(
                Objects.requireNonNull(playerId, "playerId"),
                Objects.requireNonNull(route, "route"));
    }

    public synchronized Optional<PlayerRoute> route(UUID playerId) {
        return Optional.ofNullable(routes.get(
                Objects.requireNonNull(playerId, "playerId")));
    }

    public synchronized void clear(UUID playerId) {
        routes.remove(Objects.requireNonNull(playerId, "playerId"));
    }

    public synchronized void clearAll() {
        routes.clear();
    }

    public synchronized Map<UUID, PlayerRoute> snapshot() {
        return Map.copyOf(routes);
    }
}
