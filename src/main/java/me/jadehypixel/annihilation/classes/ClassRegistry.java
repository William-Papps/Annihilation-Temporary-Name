package me.jadehypixel.annihilation.classes;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Validated insertion-ordered registry used by menus, persistence, and event routing.
 */
public final class ClassRegistry {
    private final Map<ClassId, AnnihilationClass> classes = new LinkedHashMap<>();
    private boolean frozen;

    public ClassRegistry register(AnnihilationClass annihilationClass) {
        ensureMutable();
        AnnihilationClass checked = Objects.requireNonNull(annihilationClass, "annihilationClass");
        ClassId id = Objects.requireNonNull(checked.metadata(), "metadata").id();
        AnnihilationClass existing = classes.putIfAbsent(id, checked);
        if (existing != null) {
            throw new IllegalArgumentException("Duplicate class id: " + id);
        }
        return this;
    }

    public ClassRegistry registerAll(Collection<? extends AnnihilationClass> additions) {
        Objects.requireNonNull(additions, "additions").forEach(this::register);
        return this;
    }

    public void freeze() {
        frozen = true;
    }

    public boolean isFrozen() {
        return frozen;
    }

    public Optional<AnnihilationClass> find(ClassId id) {
        return Optional.ofNullable(classes.get(Objects.requireNonNull(id, "id")));
    }

    public AnnihilationClass require(ClassId id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException("Unknown class id: " + id));
    }

    public List<AnnihilationClass> all() {
        return List.copyOf(classes.values());
    }

    public List<ClassId> ids() {
        return List.copyOf(new ArrayList<>(classes.keySet()));
    }

    public int size() {
        return classes.size();
    }

    private void ensureMutable() {
        if (frozen) {
            throw new IllegalStateException("Class registry is frozen");
        }
    }
}
