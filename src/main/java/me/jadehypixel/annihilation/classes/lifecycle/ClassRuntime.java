package me.jadehypixel.annihilation.classes.lifecycle;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Owns tasks, temporary state, and placed objects created by one player's class behavior.
 */
public final class ClassRuntime {
    private final UUID playerId;
    private final List<TrackedResource> resources = new ArrayList<>();

    public ClassRuntime(UUID playerId) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
    }

    public UUID playerId() {
        return playerId;
    }

    public RuntimeResource track(ResourceLifetime lifetime, Runnable cleanup) {
        TrackedResource resource = new TrackedResource(
                Objects.requireNonNull(lifetime, "lifetime"),
                Objects.requireNonNull(cleanup, "cleanup"));
        resources.add(resource);
        return resource;
    }

    public int cleanup(UnequipReason reason) {
        Objects.requireNonNull(reason, "reason");
        int cleaned = 0;
        RuntimeException failure = null;
        for (TrackedResource resource : List.copyOf(resources)) {
            if (!resource.isClosed() && resource.lifetime().expiresOn(reason)) {
                try {
                    resource.close();
                    cleaned++;
                } catch (RuntimeException error) {
                    if (failure == null) {
                        failure = error;
                    } else {
                        failure.addSuppressed(error);
                    }
                }
            }
        }
        resources.removeIf(TrackedResource::isClosed);
        if (failure != null) {
            throw failure;
        }
        return cleaned;
    }

    public int activeResourceCount() {
        resources.removeIf(TrackedResource::isClosed);
        return resources.size();
    }

    private final class TrackedResource implements RuntimeResource {
        private final ResourceLifetime lifetime;
        private final Runnable cleanup;
        private boolean closed;

        private TrackedResource(ResourceLifetime lifetime, Runnable cleanup) {
            this.lifetime = lifetime;
            this.cleanup = cleanup;
        }

        @Override
        public ResourceLifetime lifetime() {
            return lifetime;
        }

        @Override
        public boolean isClosed() {
            return closed;
        }

        @Override
        public void close() {
            if (closed) {
                return;
            }
            closed = true;
            try {
                cleanup.run();
            } finally {
                resources.remove(this);
            }
        }
    }
}
