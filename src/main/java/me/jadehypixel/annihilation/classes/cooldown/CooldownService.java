package me.jadehypixel.annihilation.classes.cooldown;

import me.jadehypixel.annihilation.classes.ClassId;

import java.time.Duration;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;

/**
 * Main-thread cooldown store backed by monotonic time.
 */
public final class CooldownService {
    private final MonotonicClock clock;
    private final Map<CooldownKey, Long> deadlinesNanos = new HashMap<>();

    public CooldownService() {
        this(MonotonicClock.system());
    }

    public CooldownService(MonotonicClock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public boolean tryStart(CooldownKey key, Duration duration) {
        Objects.requireNonNull(key, "key");
        validateDuration(duration);
        if (!isReady(key)) {
            return false;
        }
        start(key, duration);
        return true;
    }

    public void start(CooldownKey key, Duration duration) {
        Objects.requireNonNull(key, "key");
        long durationNanos = validateDuration(duration);
        if (durationNanos == 0) {
            deadlinesNanos.remove(key);
            return;
        }
        deadlinesNanos.put(key, clock.nanoTime() + durationNanos);
    }

    public boolean isReady(CooldownKey key) {
        return remainingNanos(Objects.requireNonNull(key, "key")) == 0;
    }

    public Duration remaining(CooldownKey key) {
        return Duration.ofNanos(remainingNanos(Objects.requireNonNull(key, "key")));
    }

    public void reduce(CooldownKey key, Duration reduction) {
        Objects.requireNonNull(key, "key");
        long reductionNanos = validateDuration(reduction);
        long remainingNanos = remainingNanos(key);
        if (remainingNanos == 0 || reductionNanos == 0) {
            return;
        }
        if (reductionNanos >= remainingNanos) {
            deadlinesNanos.remove(key);
            return;
        }
        deadlinesNanos.put(key, clock.nanoTime() + remainingNanos - reductionNanos);
    }

    public boolean reset(CooldownKey key) {
        return deadlinesNanos.remove(Objects.requireNonNull(key, "key")) != null;
    }

    public int clear(ClassId classId) {
        Objects.requireNonNull(classId, "classId");
        return removeMatching(key -> key.classId().equals(classId));
    }

    public int clear(CooldownScope scope, String subjectId) {
        Objects.requireNonNull(scope, "scope");
        String checkedSubject = Objects.requireNonNull(subjectId, "subjectId").trim();
        if (checkedSubject.isEmpty()) {
            throw new IllegalArgumentException("subjectId cannot be blank");
        }
        return removeMatching(key -> key.scope() == scope && key.subjectId().equals(checkedSubject));
    }

    public int purgeExpired() {
        long now = clock.nanoTime();
        int removed = 0;
        Iterator<Map.Entry<CooldownKey, Long>> iterator = deadlinesNanos.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue() - now <= 0) {
                iterator.remove();
                removed++;
            }
        }
        return removed;
    }

    public int activeCount() {
        purgeExpired();
        return deadlinesNanos.size();
    }

    /** Returns active cooldowns for one subject, keyed by their stable ability id. */
    public Map<String, Duration> activeFor(
            ClassId classId,
            CooldownScope scope,
            String subjectId
    ) {
        ClassId checkedClass = Objects.requireNonNull(classId, "classId");
        CooldownScope checkedScope = Objects.requireNonNull(scope, "scope");
        String checkedSubject = Objects.requireNonNull(subjectId, "subjectId").trim();
        if (checkedSubject.isEmpty()) {
            throw new IllegalArgumentException("subjectId cannot be blank");
        }
        Map<String, Duration> active = new java.util.LinkedHashMap<>();
        for (CooldownKey key : java.util.List.copyOf(deadlinesNanos.keySet())) {
            if (!key.classId().equals(checkedClass)
                    || key.scope() != checkedScope
                    || !key.subjectId().equals(checkedSubject)) {
                continue;
            }
            Duration remaining = remaining(key);
            if (!remaining.isZero()) {
                active.put(key.abilityId(), remaining);
            }
        }
        return Map.copyOf(active);
    }

    private long remainingNanos(CooldownKey key) {
        Long deadline = deadlinesNanos.get(key);
        if (deadline == null) {
            return 0;
        }
        long remaining = deadline - clock.nanoTime();
        if (remaining <= 0) {
            deadlinesNanos.remove(key);
            return 0;
        }
        return remaining;
    }

    private int removeMatching(java.util.function.Predicate<CooldownKey> predicate) {
        int before = deadlinesNanos.size();
        deadlinesNanos.keySet().removeIf(predicate);
        return before - deadlinesNanos.size();
    }

    private static long validateDuration(Duration duration) {
        Duration checked = Objects.requireNonNull(duration, "duration");
        if (checked.isNegative()) {
            throw new IllegalArgumentException("duration cannot be negative");
        }
        return checked.toNanos();
    }
}
