package me.jadehypixel.annihilation.classes.impl.spider;

import java.util.ArrayList;
import java.util.List;

/** Deterministic nearby-block scan used by Wall Climb. */
final class SpiderVineFootprint {
    private SpiderVineFootprint() {
    }

    static List<Offset> offsets(
            int horizontalRadius,
            int verticalBelow,
            int verticalAbove
    ) {
        if (horizontalRadius < 0 || verticalBelow < 0 || verticalAbove < 0) {
            throw new IllegalArgumentException("Wall Climb footprint dimensions cannot be negative");
        }
        List<Offset> offsets = new ArrayList<>();
        for (int y = -verticalBelow; y <= verticalAbove; y++) {
            for (int x = -horizontalRadius; x <= horizontalRadius; x++) {
                for (int z = -horizontalRadius; z <= horizontalRadius; z++) {
                    offsets.add(new Offset(x, y, z));
                }
            }
        }
        return List.copyOf(offsets);
    }

    record Offset(int x, int y, int z) {
    }
}
