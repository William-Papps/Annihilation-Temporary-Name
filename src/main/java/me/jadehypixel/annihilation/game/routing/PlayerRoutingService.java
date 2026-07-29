package me.jadehypixel.annihilation.game.routing;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** Thread-safe source of explicit player contexts; Bukkit effects stay in adapters. */
public final class PlayerRoutingService {
    private final Map<UUID, PlayerRoute> routes = new LinkedHashMap<>();
    private final Consumer<UUID> routeChanged;

    public PlayerRoutingService() {
        this(ignored -> {
        });
    }

    public PlayerRoutingService(Consumer<UUID> routeChanged) {
        this.routeChanged = Objects.requireNonNull(
                routeChanged, "routeChanged");
    }

    public synchronized void transition(UUID playerId, PlayerRoute route) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        PlayerRoute checkedRoute = Objects.requireNonNull(route, "route");
        PlayerRoute previous = routes.put(checkedPlayer, checkedRoute);
        if (!checkedRoute.equals(previous)) {
            routeChanged.accept(checkedPlayer);
        }
    }

    public synchronized Optional<PlayerRoute> route(UUID playerId) {
        return Optional.ofNullable(routes.get(
                Objects.requireNonNull(playerId, "playerId")));
    }

    public synchronized void clear(UUID playerId) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        if (routes.remove(checked) != null) {
            routeChanged.accept(checked);
        }
    }

    public synchronized void clearAll() {
        Set<UUID> changed = Set.copyOf(routes.keySet());
        routes.clear();
        changed.forEach(routeChanged);
    }

    public synchronized Map<UUID, PlayerRoute> snapshot() {
        return Map.copyOf(routes);
    }
}
