package me.jadehypixel.annihilation.game.hosted;

import me.jadehypixel.annihilation.game.instance.GameVisibility;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Owns one inactivity-expiring creation draft per host.
 *
 * <p>Every mutation increments a revision so an older inventory screen cannot
 * apply a stale selection.</p>
 */
public final class HostedGameDraftService {
    private final Map<UUID, Draft> byHost = new LinkedHashMap<>();
    private Duration expiry;
    private GameVisibility defaultVisibility;
    private final Predicate<String> availableMap;
    private final Clock clock;

    public HostedGameDraftService(
            Duration expiry,
            GameVisibility defaultVisibility,
            Predicate<String> availableMap,
            Clock clock
    ) {
        this.expiry = requirePositive(expiry);
        this.defaultVisibility = Objects.requireNonNull(
                defaultVisibility, "defaultVisibility");
        this.availableMap = Objects.requireNonNull(
                availableMap, "availableMap");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public synchronized Snapshot begin(UUID hostId) {
        UUID checkedHost = Objects.requireNonNull(hostId, "hostId");
        expireInactive();
        Instant now = clock.instant();
        Draft existing = byHost.get(checkedHost);
        Draft next;
        if (existing == null) {
            next = new Draft(
                    UUID.randomUUID(),
                    checkedHost,
                    null,
                    defaultVisibility,
                    1L,
                    now,
                    now);
        } else {
            next = existing.touch(now);
        }
        byHost.put(checkedHost, next);
        return next.snapshot();
    }

    public synchronized void replaceSettings(
            Duration expiry,
            GameVisibility defaultVisibility
    ) {
        this.expiry = requirePositive(expiry);
        this.defaultVisibility = Objects.requireNonNull(
                defaultVisibility, "defaultVisibility");
        expireInactive();
    }

    public synchronized Snapshot selectMap(
            UUID hostId,
            UUID draftId,
            long expectedRevision,
            String mapId
    ) {
        String checkedMap = requireMapId(mapId);
        if (!availableMap.test(checkedMap)) {
            throw new IllegalArgumentException(
                    "Map template is unavailable: " + checkedMap);
        }
        Draft current = requireDraft(
                hostId, draftId, expectedRevision);
        Draft next = current.withMap(checkedMap, clock.instant());
        byHost.put(current.hostId(), next);
        return next.snapshot();
    }

    public synchronized Snapshot selectVisibility(
            UUID hostId,
            UUID draftId,
            long expectedRevision,
            GameVisibility visibility
    ) {
        Draft current = requireDraft(
                hostId, draftId, expectedRevision);
        Draft next = current.withVisibility(
                Objects.requireNonNull(visibility, "visibility"),
                clock.instant());
        byHost.put(current.hostId(), next);
        return next.snapshot();
    }

    public synchronized Optional<Snapshot> current(UUID hostId) {
        expireInactive();
        Draft draft = byHost.get(Objects.requireNonNull(hostId, "hostId"));
        return draft == null
                ? Optional.empty()
                : Optional.of(draft.snapshot());
    }

    public synchronized Snapshot requireCurrent(
            UUID hostId,
            UUID draftId,
            long expectedRevision
    ) {
        expireInactive();
        UUID checkedHost = Objects.requireNonNull(hostId, "hostId");
        Draft draft = byHost.get(checkedHost);
        if (draft == null
                || !draft.id().equals(
                Objects.requireNonNull(draftId, "draftId"))
                || draft.revision() != expectedRevision) {
            throw new StaleDraftException(
                    "Hosted game draft is missing, expired, or stale");
        }
        return draft.snapshot();
    }

    public synchronized boolean remove(
            UUID hostId,
            UUID draftId,
            long expectedRevision
    ) {
        requireCurrent(hostId, draftId, expectedRevision);
        return byHost.remove(hostId) != null;
    }

    public synchronized boolean remove(UUID hostId) {
        return byHost.remove(Objects.requireNonNull(
                hostId, "hostId")) != null;
    }

    public synchronized int expireInactive() {
        Instant cutoff = clock.instant().minus(expiry);
        int before = byHost.size();
        byHost.values().removeIf(draft ->
                !draft.updatedAt().isAfter(cutoff));
        return before - byHost.size();
    }

    public synchronized int size() {
        expireInactive();
        return byHost.size();
    }

    public synchronized void clear() {
        byHost.clear();
    }

    private Draft requireDraft(
            UUID hostId,
            UUID draftId,
            long expectedRevision
    ) {
        Snapshot snapshot = requireCurrent(
                hostId, draftId, expectedRevision);
        return byHost.get(snapshot.hostId());
    }

    private static Duration requirePositive(Duration expiry) {
        Duration checked = Objects.requireNonNull(expiry, "expiry");
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException("expiry must be positive");
        }
        return checked;
    }

    private static String requireMapId(String value) {
        String checked = Objects.requireNonNull(value, "mapId").trim();
        if (!checked.matches("[a-z0-9_-]+")) {
            throw new IllegalArgumentException(
                    "mapId must use lower-case letters, digits, _ or -");
        }
        return checked;
    }

    public record Snapshot(
            UUID id,
            UUID hostId,
            Optional<String> mapId,
            GameVisibility visibility,
            long revision,
            Instant createdAt,
            Instant updatedAt
    ) {
        public Snapshot {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(hostId, "hostId");
            mapId = Objects.requireNonNull(mapId, "mapId");
            Objects.requireNonNull(visibility, "visibility");
            if (revision < 1L) {
                throw new IllegalArgumentException(
                        "revision must be positive");
            }
            Objects.requireNonNull(createdAt, "createdAt");
            Objects.requireNonNull(updatedAt, "updatedAt");
        }

        public boolean complete() {
            return mapId.isPresent();
        }
    }

    private record Draft(
            UUID id,
            UUID hostId,
            String mapId,
            GameVisibility visibility,
            long revision,
            Instant createdAt,
            Instant updatedAt
    ) {
        private Draft {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(hostId, "hostId");
            Objects.requireNonNull(visibility, "visibility");
            Objects.requireNonNull(createdAt, "createdAt");
            Objects.requireNonNull(updatedAt, "updatedAt");
        }

        private Draft touch(Instant now) {
            return new Draft(
                    id,
                    hostId,
                    mapId,
                    visibility,
                    revision + 1L,
                    createdAt,
                    now);
        }

        private Draft withMap(String nextMapId, Instant now) {
            return new Draft(
                    id,
                    hostId,
                    nextMapId,
                    visibility,
                    revision + 1L,
                    createdAt,
                    now);
        }

        private Draft withVisibility(
                GameVisibility nextVisibility,
                Instant now
        ) {
            return new Draft(
                    id,
                    hostId,
                    mapId,
                    nextVisibility,
                    revision + 1L,
                    createdAt,
                    now);
        }

        private Snapshot snapshot() {
            return new Snapshot(
                    id,
                    hostId,
                    Optional.ofNullable(mapId),
                    visibility,
                    revision,
                    createdAt,
                    updatedAt);
        }
    }

    public static final class StaleDraftException
            extends IllegalStateException {
        public StaleDraftException(String message) {
            super(message);
        }
    }
}
