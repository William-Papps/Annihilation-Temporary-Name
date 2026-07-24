package me.jadehypixel.annihilation.classes.item;

import java.util.Objects;

public record LoadoutEntry(ClassItemDefinition item, LoadoutPosition defaultPosition) {
    public LoadoutEntry {
        item = Objects.requireNonNull(item, "item");
        defaultPosition = Objects.requireNonNull(defaultPosition, "defaultPosition");
    }
}
