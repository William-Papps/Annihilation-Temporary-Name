package me.jadehypixel.annihilation.classes.impl.healer;

import java.util.Objects;
import java.util.UUID;

record HealerTargetCandidate(UUID playerId, double health, double distanceSquared) {
    HealerTargetCandidate {
        playerId = Objects.requireNonNull(playerId, "playerId");
        if (!Double.isFinite(health) || health < 0.0D) {
            throw new IllegalArgumentException("health must be finite and non-negative");
        }
        if (!Double.isFinite(distanceSquared) || distanceSquared < 0.0D) {
            throw new IllegalArgumentException("distanceSquared must be finite and non-negative");
        }
    }
}
