package dev.annihilation.anticheat.common.config;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/** Atomically publishes complete validated snapshots and retains the last valid value on failure. */
public final class ReloadableSnapshot<T> {
    private final AtomicReference<T> current = new AtomicReference<>();

    public T initialize(Supplier<T> loader) {
        T loaded = Objects.requireNonNull(loader, "loader").get();
        current.set(Objects.requireNonNull(loaded, "loaded"));
        return loaded;
    }

    public boolean reload(Supplier<T> loader) {
        try {
            T loaded = Objects.requireNonNull(loader, "loader").get();
            current.set(Objects.requireNonNull(loaded, "loaded"));
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public T current() {
        T value = current.get();
        if (value == null) throw new IllegalStateException("snapshot has not been initialized");
        return value;
    }
}
