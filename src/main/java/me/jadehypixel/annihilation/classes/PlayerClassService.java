package me.jadehypixel.annihilation.classes;

import me.jadehypixel.annihilation.classes.lifecycle.ClassPlayerContext;
import me.jadehypixel.annihilation.classes.lifecycle.ClassRuntime;
import me.jadehypixel.annihilation.classes.lifecycle.UnequipReason;
import me.jadehypixel.annihilation.classes.unlock.ClassAccessProvider;
import me.jadehypixel.annihilation.classes.unlock.ClassAvailabilityService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Owns selected versus equipped class transitions. Persistence and Bukkit player lookup are
 * intentionally adapters outside this core service.
 */
public final class PlayerClassService {
    private final ClassRegistry registry;
    private final ClassId defaultClassId;
    private final ClassAvailabilityService availability;
    private final Map<UUID, ClassId> selected = new HashMap<>();
    private final Map<UUID, ClassId> active = new HashMap<>();
    private final Map<UUID, ClassRuntime> runtimes = new HashMap<>();

    public PlayerClassService(ClassRegistry registry, ClassId defaultClassId) {
        this(registry, defaultClassId, ClassAccessProvider.unrestricted());
    }

    public PlayerClassService(
            ClassRegistry registry,
            ClassId defaultClassId,
            ClassAccessProvider accessProvider
    ) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.defaultClassId = Objects.requireNonNull(defaultClassId, "defaultClassId");
        this.availability = new ClassAvailabilityService(accessProvider);
        registry.require(defaultClassId);
    }

    public void select(UUID playerId, ClassId classId) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        ClassId checkedClass = Objects.requireNonNull(classId, "classId");
        AnnihilationClass selectedClass = registry.require(checkedClass);
        ensureAvailable(checkedPlayer, selectedClass);
        ClassId activeClass = active.get(checkedPlayer);
        if (activeClass != null && !activeClass.equals(checkedClass)) {
            registry.require(activeClass).onSelectionChangedAway(
                    new ClassPlayerContext(checkedPlayer, runtime(checkedPlayer)));
        }
        selected.put(checkedPlayer, checkedClass);
    }

    public ClassId selected(UUID playerId) {
        return selected.getOrDefault(Objects.requireNonNull(playerId, "playerId"), defaultClassId);
    }

    public boolean canUse(UUID playerId, ClassId classId) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        AnnihilationClass annihilationClass = registry.require(
                Objects.requireNonNull(classId, "classId"));
        return availability.canUse(checkedPlayer, annihilationClass);
    }

    public Optional<ClassId> active(UUID playerId) {
        return Optional.ofNullable(active.get(Objects.requireNonNull(playerId, "playerId")));
    }

    public boolean activateSelected(UUID playerId) {
        return activate(playerId, selected(playerId));
    }

    public boolean activate(UUID playerId, ClassId classId) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        ClassId checkedClass = Objects.requireNonNull(classId, "classId");
        AnnihilationClass next = registry.require(checkedClass);
        ensureAvailable(checkedPlayer, next);
        if (checkedClass.equals(active.get(checkedPlayer))) {
            return false;
        }

        deactivate(checkedPlayer, UnequipReason.CLASS_CHANGE);
        ClassRuntime runtime = runtime(checkedPlayer);
        active.put(checkedPlayer, checkedClass);
        try {
            next.onEquip(new ClassPlayerContext(checkedPlayer, runtime));
        } catch (RuntimeException error) {
            active.remove(checkedPlayer);
            try {
                runtime.cleanup(UnequipReason.CLASS_CHANGE);
            } catch (RuntimeException cleanupError) {
                error.addSuppressed(cleanupError);
            }
            throw error;
        }
        return true;
    }

    public boolean deactivate(UUID playerId, UnequipReason reason) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        UnequipReason checkedReason = Objects.requireNonNull(reason, "reason");
        ClassId previousId = active.remove(checkedPlayer);
        ClassRuntime runtime = runtime(checkedPlayer);
        RuntimeException failure = null;
        if (previousId != null) {
            try {
                registry.require(previousId).onUnequip(
                        new ClassPlayerContext(checkedPlayer, runtime), checkedReason);
            } catch (RuntimeException error) {
                failure = error;
            }
        }
        try {
            runtime.cleanup(checkedReason);
        } catch (RuntimeException cleanupError) {
            if (failure == null) {
                failure = cleanupError;
            } else {
                failure.addSuppressed(cleanupError);
            }
        }
        discardEmptyRuntime(checkedPlayer, runtime);
        if (failure != null) {
            throw failure;
        }
        return previousId != null;
    }

    public void deactivateAll(UnequipReason reason) {
        RuntimeException failure = null;
        for (UUID playerId : new ArrayList<>(runtimes.keySet())) {
            try {
                deactivate(playerId, reason);
            } catch (RuntimeException error) {
                if (failure == null) {
                    failure = error;
                } else {
                    failure.addSuppressed(error);
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    public ClassRuntime runtime(UUID playerId) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        return runtimes.computeIfAbsent(checkedPlayer, ClassRuntime::new);
    }

    private void discardEmptyRuntime(UUID playerId, ClassRuntime runtime) {
        if (runtime.activeResourceCount() == 0 && !active.containsKey(playerId)) {
            runtimes.remove(playerId, runtime);
        }
    }

    private void ensureAvailable(UUID playerId, AnnihilationClass annihilationClass) {
        if (!availability.canUse(playerId, annihilationClass)) {
            throw new IllegalStateException(
                    "Player " + playerId + " cannot use class " + annihilationClass.metadata().id());
        }
    }
}
