package me.jadehypixel.annihilation.movement;

import java.util.UUID;

/**
 * Query boundary for class-created movement restrictions and immunity.
 */
@FunctionalInterface
public interface MovementStatusService {
    boolean isImmobilized(UUID playerId);

    default boolean isMovementImmune(UUID playerId) {
        return false;
    }

    static MovementStatusService none() {
        return playerId -> false;
    }
}
