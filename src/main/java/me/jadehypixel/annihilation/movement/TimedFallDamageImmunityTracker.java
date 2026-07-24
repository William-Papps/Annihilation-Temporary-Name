package me.jadehypixel.annihilation.movement;

import me.jadehypixel.annihilation.classes.scheduler.ClassScheduler;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Owns one refreshable timed fall-immunity grant per player for a single ability source.
 */
public final class TimedFallDamageImmunityTracker {
    private final FallDamageImmunityService immunities;
    private final ClassScheduler scheduler;
    private final Map<UUID, Grant> grants = new HashMap<>();

    public TimedFallDamageImmunityTracker(
            FallDamageImmunityService immunities,
            ClassScheduler scheduler
    ) {
        this.immunities = Objects.requireNonNull(immunities, "immunities");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    public void grant(UUID playerId, long durationTicks) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        if (durationTicks < 0L) {
            throw new IllegalArgumentException("durationTicks cannot be negative");
        }
        revoke(checkedPlayer);
        if (durationTicks == 0L) {
            return;
        }
        FallDamageImmunityService.Registration registration =
                immunities.grant(checkedPlayer);
        ScheduledTask endTask = scheduler.runLater(
                durationTicks, () -> expire(checkedPlayer, registration));
        grants.put(checkedPlayer, new Grant(registration, endTask));
    }

    public boolean isTracked(UUID playerId) {
        return grants.containsKey(Objects.requireNonNull(playerId, "playerId"));
    }

    public void revoke(UUID playerId) {
        Grant grant = grants.remove(Objects.requireNonNull(playerId, "playerId"));
        if (grant == null) {
            return;
        }
        grant.registration().close();
        if (!grant.endTask().isCancelled()) {
            grant.endTask().cancel();
        }
    }

    public void clear() {
        for (UUID playerId : new ArrayList<>(grants.keySet())) {
            revoke(playerId);
        }
    }

    private void expire(
            UUID playerId,
            FallDamageImmunityService.Registration expectedRegistration
    ) {
        Grant current = grants.get(playerId);
        if (current != null && current.registration() == expectedRegistration) {
            revoke(playerId);
        }
    }

    private record Grant(
            FallDamageImmunityService.Registration registration,
            ScheduledTask endTask
    ) {
    }
}
