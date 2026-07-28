package dev.annihilation.anticheat.replay;

import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.simulation.collision.CollisionAvailability;
import dev.annihilation.anticheat.simulation.collision.CollisionSnapshot;
import java.util.Objects;

final class FlatGroundCollisionSnapshot implements CollisionSnapshot {
    private final WorldKey world;
    private final int groundY;

    FlatGroundCollisionSnapshot(WorldKey world, int groundY) {
        this.world = Objects.requireNonNull(world, "world");
        this.groundY = groundY;
    }

    @Override
    public WorldKey world() {
        return world;
    }

    @Override
    public long version() {
        return 1L;
    }

    @Override
    public CollisionAvailability availability() {
        return CollisionAvailability.AVAILABLE;
    }

    @Override
    public boolean isFullBlock(int x, int y, int z) {
        return y <= groundY;
    }
}
