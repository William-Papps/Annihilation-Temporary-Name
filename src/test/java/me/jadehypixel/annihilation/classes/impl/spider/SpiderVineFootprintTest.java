package me.jadehypixel.annihilation.classes.impl.spider;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpiderVineFootprintTest {
    @Test
    void defaultFootprintScansNearbyBlocksAtFeetAndAbove() {
        List<SpiderVineFootprint.Offset> offsets =
                SpiderVineFootprint.offsets(1, 0, 2);

        assertEquals(27, offsets.size());
        assertTrue(offsets.contains(new SpiderVineFootprint.Offset(-1, 0, -1)));
        assertTrue(offsets.contains(new SpiderVineFootprint.Offset(0, 1, 0)));
        assertTrue(offsets.contains(new SpiderVineFootprint.Offset(1, 2, 1)));
    }
}
