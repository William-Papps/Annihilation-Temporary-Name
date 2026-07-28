package dev.annihilation.anticheat.common.integration;

import dev.annihilation.anticheat.api.ActionStatus;
import dev.annihilation.anticheat.api.ActiveTrustedAction;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.TrustedActionHandle;
import dev.annihilation.anticheat.api.TrustedServerAction;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

public final class TrustedActionRegistry {
    private static final int MAXIMUM_ACTIVE_PER_PLAYER = 64;
    private final LongSupplier nanoClock;
    private final LongSupplier tickClock;
    private final Map<PlayerKey, Map<UUID, Entry>> actions = new ConcurrentHashMap<>();

    public TrustedActionRegistry() {
        this(System::nanoTime, () -> 0L);
    }

    public TrustedActionRegistry(LongSupplier nanoClock) {
        this(nanoClock, () -> 0L);
    }

    public TrustedActionRegistry(LongSupplier nanoClock, LongSupplier tickClock) {
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock");
        this.tickClock = Objects.requireNonNull(tickClock, "tickClock");
    }

    public TrustedActionHandle register(TrustedServerAction action) {
        Objects.requireNonNull(action, "action");
        long now = nanoClock.getAsLong();
        Map<UUID, Entry> playerActions = actions.computeIfAbsent(action.player(), ignored -> new ConcurrentHashMap<>());
        purge(playerActions, now);
        if (playerActions.size() >= MAXIMUM_ACTIVE_PER_PLAYER) {
            throw new IllegalStateException("trusted action quota exceeded for player");
        }
        UUID id = UUID.randomUUID();
        long startTick = Math.max(0L, tickClock.getAsLong());
        long durationTicks = Math.max(1L, (action.lifetime().duration().toMillis() + 49L) / 50L);
        Entry entry = new Entry(id, action, now, action.lifetime().expiresAt(now), startTick,
                Math.addExact(startTick, durationTicks), nanoClock);
        playerActions.put(id, entry);
        return entry;
    }

    public List<TrustedServerAction> active(PlayerKey player) {
        Map<UUID, Entry> playerActions = actions.get(Objects.requireNonNull(player, "player"));
        if (playerActions == null) {
            return List.of();
        }
        purge(playerActions, nanoClock.getAsLong());
        List<Entry> entries = new ArrayList<>(playerActions.values());
        entries.sort(Comparator.comparing(Entry::id));
        return entries.stream().filter(Entry::active).map(Entry::action).toList();
    }

    public List<ActiveTrustedAction> activeViews(PlayerKey player) {
        Map<UUID, Entry> playerActions = actions.get(Objects.requireNonNull(player, "player"));
        if (playerActions == null) return List.of();
        purge(playerActions, nanoClock.getAsLong());
        List<Entry> entries = new ArrayList<>(playerActions.values());
        entries.sort(Comparator.comparing(Entry::id));
        return entries.stream().filter(Entry::active).map(Entry::view).toList();
    }

    public void clear(PlayerKey player) {
        actions.remove(Objects.requireNonNull(player, "player"));
    }

    private static void purge(Map<UUID, Entry> entries, long now) {
        entries.values().forEach(entry -> entry.expireIfNeeded(now));
        entries.entrySet().removeIf(entry -> !entry.getValue().active());
    }

    private static final class Entry implements TrustedActionHandle {
        private final UUID id;
        private final TrustedServerAction action;
        private final long registeredAtNanos;
        private final long expiresAtNanos;
        private final long startTick;
        private final long expiryTick;
        private final LongSupplier nanoClock;
        private final AtomicReference<ActionStatus> status = new AtomicReference<>(ActionStatus.PENDING);

        private Entry(UUID id, TrustedServerAction action, long registeredAtNanos, long expiresAtNanos,
                      long startTick, long expiryTick, LongSupplier nanoClock) {
            this.id = id;
            this.action = action;
            this.registeredAtNanos = registeredAtNanos;
            this.expiresAtNanos = expiresAtNanos;
            this.startTick = startTick;
            this.expiryTick = expiryTick;
            this.nanoClock = nanoClock;
        }

        @Override
        public UUID id() {
            return id;
        }

        @Override
        public long startTick() { return startTick; }

        @Override
        public long expiryTick() { return expiryTick; }

        @Override
        public long registeredAtNanos() { return registeredAtNanos; }

        @Override
        public long expiresAtNanos() { return expiresAtNanos; }

        private TrustedServerAction action() {
            return action;
        }

        @Override
        public ActionStatus status() {
            expireIfNeeded(nanoClock.getAsLong());
            return status.get();
        }

        @Override
        public boolean markApplied() {
            return status.compareAndSet(ActionStatus.PENDING, ActionStatus.APPLIED);
        }

        @Override
        public boolean cancel() {
            return status.compareAndSet(ActionStatus.PENDING, ActionStatus.CANCELLED);
        }

        @Override
        public boolean revoke() {
            ActionStatus current = status();
            return (current == ActionStatus.PENDING || current == ActionStatus.APPLIED)
                    && status.compareAndSet(current, ActionStatus.REVOKED);
        }

        private void expireIfNeeded(long now) {
            ActionStatus current = status.get();
            if (now >= expiresAtNanos && (current == ActionStatus.PENDING || current == ActionStatus.APPLIED)) {
                status.compareAndSet(current, ActionStatus.EXPIRED);
            }
        }

        private boolean active() {
            ActionStatus current = status();
            return current == ActionStatus.PENDING || current == ActionStatus.APPLIED;
        }

        private ActiveTrustedAction view() {
            return new ActiveTrustedAction(id, startTick, expiryTick, registeredAtNanos,
                    expiresAtNanos, action);
        }
    }
}
