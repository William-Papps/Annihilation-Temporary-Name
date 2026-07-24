package me.jadehypixel.annihilation.classes.lifecycle;

import java.util.Objects;
import java.util.UUID;

public record ClassPlayerContext(UUID playerId, ClassRuntime runtime) {
    public ClassPlayerContext {
        playerId = Objects.requireNonNull(playerId, "playerId");
        runtime = Objects.requireNonNull(runtime, "runtime");
        if (!runtime.playerId().equals(playerId)) {
            throw new IllegalArgumentException("Runtime belongs to a different player");
        }
    }
}
