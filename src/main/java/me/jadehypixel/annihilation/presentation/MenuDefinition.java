package me.jadehypixel.annihilation.presentation;

import net.kyori.adventure.text.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Immutable menu presentation and semantic item actions. */
public record MenuDefinition(
        String id,
        Component title,
        int rows,
        List<Integer> contentSlots,
        Map<String, Entry> entries) {

    public MenuDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(title, "title");
        if (rows < 1 || rows > 6) {
            throw new IllegalArgumentException("Menu rows must be from 1 to 6");
        }
        contentSlots = List.copyOf(contentSlots);
        entries = Map.copyOf(entries);
    }

    public int size() {
        return rows * 9;
    }

    public Optional<Entry> entry(String id) {
        return Optional.ofNullable(entries.get(id));
    }

    public Entry requireEntry(String id) {
        return entry(id).orElseThrow(() -> new IllegalArgumentException(
                "Menu " + this.id + " has no entry " + id));
    }

    public Optional<Entry> entryAtSlot(int slot) {
        return entries.values().stream().filter(entry -> entry.slot() == slot).findFirst();
    }

    public record Entry(int slot, ConfiguredItemDefinition item) {
        public Entry {
            Objects.requireNonNull(item, "item");
        }
    }
}
