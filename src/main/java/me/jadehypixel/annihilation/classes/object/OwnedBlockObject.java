package me.jadehypixel.annihilation.classes.object;

import java.util.Objects;
import java.util.UUID;

public record OwnedBlockObject<T>(UUID ownerId, T value) {
    public OwnedBlockObject {
        ownerId = Objects.requireNonNull(ownerId, "ownerId");
        value = Objects.requireNonNull(value, "value");
    }
}
