package dev.annihilation.anticheat.paper;

import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class PlayerConnectionRegistry {
    private final Map<UUID, ConnectionView> views = new ConcurrentHashMap<>();
    private final Map<UUID, WorldPosition> intendedTeleports = new ConcurrentHashMap<>();

    void update(UUID player, int entityId, WorldKey world) {
        views.put(player, new ConnectionView(entityId, world));
    }

    Optional<ConnectionView> view(UUID player) {
        return Optional.ofNullable(views.get(player));
    }

    void intendTeleport(UUID player, WorldPosition destination) {
        intendedTeleports.put(player, destination);
    }

    Optional<WorldPosition> consumeIntendedTeleport(UUID player) {
        return Optional.ofNullable(intendedTeleports.remove(player));
    }

    void remove(UUID player) {
        views.remove(player);
        intendedTeleports.remove(player);
    }

    record ConnectionView(int entityId, WorldKey world) {
    }
}
