package me.jadehypixel.annihilation.classes.impl.neptune;

import java.util.LinkedHashSet;
import java.util.Set;

/** Bukkit-independent rasterization of the current 11x7 cardinal Ground Freeze platform. */
final class NeptuneFreezeFootprint {
    private NeptuneFreezeFootprint() {
    }

    static Set<Offset> offsets(
            float yaw,
            int cardinalForwardReach,
            int diagonalForwardReach,
            int backwardReach,
            int halfWidth
    ) {
        Direction direction = Direction.fromYaw(yaw);
        int forwardLimit = direction.diagonal
                ? diagonalForwardReach * 2 : cardinalForwardReach;
        int backwardLimit = direction.diagonal ? backwardReach * 2 : backwardReach;
        int sideLimit = direction.diagonal ? halfWidth * 2 : halfWidth;
        int radius = Math.max(cardinalForwardReach, diagonalForwardReach) + halfWidth;
        Set<Offset> result = new LinkedHashSet<>();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                int forward = x * direction.x + z * direction.z;
                int side = x * -direction.z + z * direction.x;
                if (forward >= -backwardLimit
                        && forward <= forwardLimit
                        && Math.abs(side) <= sideLimit) {
                    result.add(new Offset(x, z));
                }
            }
        }
        return Set.copyOf(result);
    }

    record Offset(int x, int z) {
    }

    private enum Direction {
        SOUTH(0, 1, false),
        SOUTH_WEST(-1, 1, true),
        WEST(-1, 0, false),
        NORTH_WEST(-1, -1, true),
        NORTH(0, -1, false),
        NORTH_EAST(1, -1, true),
        EAST(1, 0, false),
        SOUTH_EAST(1, 1, true);

        private final int x;
        private final int z;
        private final boolean diagonal;

        Direction(int x, int z, boolean diagonal) {
            this.x = x;
            this.z = z;
            this.diagonal = diagonal;
        }

        private static Direction fromYaw(float yaw) {
            int octant = Math.floorMod((int) Math.floor((yaw + 22.5D) / 45.0D), 8);
            return values()[octant];
        }
    }
}
