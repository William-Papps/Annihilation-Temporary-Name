package me.jadehypixel.annihilation.classes.item;

import me.jadehypixel.annihilation.classes.ClassId;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Validated ordered loadout. Overlay replaces entries by stable item ID or occupied position.
 */
public final class ClassLoadout {
    private final ClassId classId;
    private final List<LoadoutEntry> entries;

    public ClassLoadout(ClassId classId, List<LoadoutEntry> entries) {
        this.classId = Objects.requireNonNull(classId, "classId");
        this.entries = validate(classId, entries);
    }

    public static ClassLoadout empty(ClassId classId) {
        return new ClassLoadout(classId, List.of());
    }

    public static ClassLoadout overlay(ClassLoadout base, ClassLoadout overrides) {
        Objects.requireNonNull(base, "base");
        Objects.requireNonNull(overrides, "overrides");
        if (!base.classId.equals(overrides.classId)) {
            throw new IllegalArgumentException("Cannot merge loadouts for different classes");
        }

        List<LoadoutEntry> merged = new ArrayList<>(base.entries);
        for (LoadoutEntry replacement : overrides.entries) {
            merged.removeIf(existing -> existing.item().id().equals(replacement.item().id())
                    || existing.defaultPosition().equals(replacement.defaultPosition()));
            merged.add(replacement);
        }
        return new ClassLoadout(base.classId, merged);
    }

    public ClassId classId() {
        return classId;
    }

    public List<LoadoutEntry> entries() {
        return entries;
    }

    public LoadoutEntry require(ClassItemId itemId) {
        return find(itemId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown loadout item: " + itemId));
    }

    public Optional<LoadoutEntry> find(ClassItemId itemId) {
        Objects.requireNonNull(itemId, "itemId");
        return entries.stream()
                .filter(entry -> entry.item().id().equals(itemId))
                .findFirst();
    }

    private static List<LoadoutEntry> validate(ClassId classId, List<LoadoutEntry> entries) {
        List<LoadoutEntry> copy = List.copyOf(Objects.requireNonNull(entries, "entries"));
        Map<ClassItemId, LoadoutEntry> byId = new LinkedHashMap<>();
        Map<LoadoutPosition, LoadoutEntry> byPosition = new LinkedHashMap<>();
        for (LoadoutEntry entry : copy) {
            if (!entry.item().id().classId().equals(classId)) {
                throw new IllegalArgumentException(
                        "Loadout item belongs to a different class: " + entry.item().id());
            }
            if (byId.putIfAbsent(entry.item().id(), entry) != null) {
                throw new IllegalArgumentException("Duplicate loadout item: " + entry.item().id());
            }
            if (byPosition.putIfAbsent(entry.defaultPosition(), entry) != null) {
                throw new IllegalArgumentException(
                        "Duplicate loadout position: " + entry.defaultPosition());
            }
        }
        return copy;
    }
}
