package dev.annihilation.anticheat.simulation.collision;

import dev.annihilation.anticheat.api.WorldKey;

public interface CollisionSnapshot {
    WorldKey world();

    long version();

    CollisionAvailability availability();

    boolean isFullBlock(int x, int y, int z);
}
