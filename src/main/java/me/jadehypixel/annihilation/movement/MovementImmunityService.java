package me.jadehypixel.annihilation.movement;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Main-thread registry for temporary immunity to class-created movement and native knockback.
 */
public final class MovementImmunityService {
    private final Map<UUID, Set<Registration>> grants = new HashMap<>();

    public Registration grant(UUID playerId) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        Registration registration = new Registration(checked);
        grants.computeIfAbsent(checked, ignored -> new HashSet<>()).add(registration);
        return registration;
    }

    public boolean isImmune(UUID playerId) {
        return grants.containsKey(Objects.requireNonNull(playerId, "playerId"));
    }

    public void clear() {
        grants.values().forEach(registrations -> registrations.forEach(
                registration -> registration.closed = true));
        grants.clear();
    }

    public final class Registration implements AutoCloseable {
        private final UUID playerId;
        private boolean closed;

        private Registration(UUID playerId) {
            this.playerId = playerId;
        }

        public boolean isClosed() {
            return closed;
        }

        @Override
        public void close() {
            if (closed) {
                return;
            }
            closed = true;
            Set<Registration> registrations = grants.get(playerId);
            if (registrations == null) {
                return;
            }
            registrations.remove(this);
            if (registrations.isEmpty()) {
                grants.remove(playerId);
            }
        }
    }
}
