package me.jadehypixel.annihilation.classes.object;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Constant-time lookup for portals, pads, traps, buff boxes, caches, and related block objects.
 */
public final class BlockObjectIndex<T> {
    private final Map<BlockPosition, OwnedBlockObject<T>> objects = new LinkedHashMap<>();

    public void put(BlockPosition position, UUID ownerId, T value) {
        BlockPosition checkedPosition = Objects.requireNonNull(position, "position");
        OwnedBlockObject<T> replacement = new OwnedBlockObject<>(ownerId, value);
        if (objects.putIfAbsent(checkedPosition, replacement) != null) {
            throw new IllegalStateException("A class object already occupies " + checkedPosition);
        }
    }

    public Optional<OwnedBlockObject<T>> find(BlockPosition position) {
        return Optional.ofNullable(objects.get(Objects.requireNonNull(position, "position")));
    }

    public Optional<OwnedBlockObject<T>> remove(BlockPosition position) {
        return Optional.ofNullable(objects.remove(Objects.requireNonNull(position, "position")));
    }

    public List<Map.Entry<BlockPosition, OwnedBlockObject<T>>> ownedBy(UUID ownerId) {
        UUID checkedOwner = Objects.requireNonNull(ownerId, "ownerId");
        return objects.entrySet().stream()
                .filter(entry -> entry.getValue().ownerId().equals(checkedOwner))
                .map(Map.Entry::copyOf)
                .toList();
    }

    public List<Map.Entry<BlockPosition, OwnedBlockObject<T>>> entries() {
        return objects.entrySet().stream()
                .map(Map.Entry::copyOf)
                .toList();
    }

    public int removeOwnedBy(UUID ownerId) {
        int before = objects.size();
        UUID checkedOwner = Objects.requireNonNull(ownerId, "ownerId");
        objects.entrySet().removeIf(entry -> entry.getValue().ownerId().equals(checkedOwner));
        return before - objects.size();
    }

    public int size() {
        return objects.size();
    }

    public void clear() {
        objects.clear();
    }
}
