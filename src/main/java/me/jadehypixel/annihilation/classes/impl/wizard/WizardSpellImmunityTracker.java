package me.jadehypixel.annihilation.classes.impl.wizard;

import me.jadehypixel.annihilation.classes.cooldown.MonotonicClock;

import java.time.Duration;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Global target immunity to a repeated Wizard damage spell, regardless of its caster. */
final class WizardSpellImmunityTracker {
    private final MonotonicClock clock;
    private final Map<Key, Long> deadlines = new HashMap<>();

    WizardSpellImmunityTracker() {
        this(MonotonicClock.system());
    }

    WizardSpellImmunityTracker(MonotonicClock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    boolean isImmune(UUID targetId, WizardSpell spell) {
        Key key = new Key(targetId, spell);
        Long deadline = deadlines.get(key);
        if (deadline == null) {
            return false;
        }
        if (deadline - clock.nanoTime() <= 0L) {
            deadlines.remove(key);
            return false;
        }
        return true;
    }

    void mark(UUID targetId, WizardSpell spell, Duration duration) {
        Key key = new Key(targetId, spell);
        Duration checked = Objects.requireNonNull(duration, "duration");
        if (checked.isNegative()) {
            throw new IllegalArgumentException("duration cannot be negative");
        }
        if (checked.isZero()) {
            deadlines.remove(key);
            return;
        }
        deadlines.put(key, Math.addExact(clock.nanoTime(), checked.toNanos()));
    }

    void clear(UUID targetId) {
        UUID checked = Objects.requireNonNull(targetId, "targetId");
        deadlines.keySet().removeIf(key -> key.targetId.equals(checked));
    }

    void clear() {
        deadlines.clear();
    }

    int activeCount() {
        long now = clock.nanoTime();
        Iterator<Long> iterator = deadlines.values().iterator();
        while (iterator.hasNext()) {
            if (iterator.next() - now <= 0L) {
                iterator.remove();
            }
        }
        return deadlines.size();
    }

    private record Key(UUID targetId, WizardSpell spell) {
        private Key {
            Objects.requireNonNull(targetId, "targetId");
            Objects.requireNonNull(spell, "spell");
        }
    }
}
