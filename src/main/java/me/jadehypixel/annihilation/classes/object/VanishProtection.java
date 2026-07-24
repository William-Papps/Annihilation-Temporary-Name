package me.jadehypixel.annihilation.classes.object;

import java.util.Objects;
import java.util.UUID;

/** Class-owned status which prevents a player from entering a vanished state. */
@FunctionalInterface
public interface VanishProtection {
    boolean preventsVanish(UUID playerId);

    static VanishProtection none() {
        return playerId -> {
            Objects.requireNonNull(playerId, "playerId");
            return false;
        };
    }
}
