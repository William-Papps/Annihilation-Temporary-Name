package me.jadehypixel.annihilation.movement;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Main-thread registry for temporary class-created movement locks. */
public final class MovementLockService {
    private final Map<UUID, Set<Registration>> locks = new HashMap<>();

    public Registration lock(UUID playerId) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        Registration registration = new Registration(checked);
        locks.computeIfAbsent(checked, ignored -> new HashSet<>()).add(registration);
        return registration;
    }

    public boolean isLocked(UUID playerId) {
        return locks.containsKey(Objects.requireNonNull(playerId, "playerId"));
    }

    public void clear() {
        locks.values().forEach(registrations -> registrations.forEach(
                registration -> registration.closed = true));
        locks.clear();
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
            Set<Registration> registrations = locks.get(playerId);
            if (registrations == null) {
                return;
            }
            registrations.remove(this);
            if (registrations.isEmpty()) {
                locks.remove(playerId);
            }
        }
    }
}
