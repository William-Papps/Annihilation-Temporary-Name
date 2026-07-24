package me.jadehypixel.annihilation.classes.item;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Resolves saved inventory preferences without allowing duplicates or invalid equipment movement.
 */
public final class LoadoutLayoutResolver {
    public Map<Integer, LoadoutEntry> resolve(
            ClassLoadout loadout,
            Map<Integer, String> savedLayout
    ) {
        Objects.requireNonNull(loadout, "loadout");
        Objects.requireNonNull(savedLayout, "savedLayout");
        Map<String, LoadoutEntry> movableItems = new HashMap<>();
        for (LoadoutEntry entry : loadout.entries()) {
            if (entry.defaultPosition() instanceof InventoryPosition) {
                movableItems.put(entry.item().id().itemId(), entry);
            }
        }

        Map<Integer, LoadoutEntry> resolved = new LinkedHashMap<>();
        Set<ClassItemId> placed = new HashSet<>();
        savedLayout.entrySet().stream()
                .sorted(Comparator.comparingInt(Map.Entry::getKey))
                .forEach(saved -> {
                    int slot = saved.getKey();
                    LoadoutEntry entry = movableItems.get(saved.getValue());
                    if (slot >= 0 && slot <= 35 && entry != null
                            && !resolved.containsKey(slot) && placed.add(entry.item().id())) {
                        resolved.put(slot, entry);
                    }
                });

        for (LoadoutEntry entry : loadout.entries()) {
            if (!(entry.defaultPosition() instanceof InventoryPosition position)
                    || placed.contains(entry.item().id())) {
                continue;
            }
            int slot = !resolved.containsKey(position.slot())
                    ? position.slot()
                    : firstFreeSlot(resolved);
            resolved.put(slot, entry);
            placed.add(entry.item().id());
        }
        return Map.copyOf(resolved);
    }

    private static int firstFreeSlot(Map<Integer, LoadoutEntry> resolved) {
        for (int slot = 0; slot <= 35; slot++) {
            if (!resolved.containsKey(slot)) {
                return slot;
            }
        }
        throw new IllegalStateException("Loadout has more inventory items than available slots");
    }
}
