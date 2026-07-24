package me.jadehypixel.annihilation.classes.impl.neptune;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NeptuneFreezeFootprintTest {
    @Test
    void cardinalPlatformIsExactlyElevenBySevenAndReachesEightAhead() {
        Set<NeptuneFreezeFootprint.Offset> offsets =
                NeptuneFreezeFootprint.offsets(0.0F, 8, 6, 2, 3);

        assertEquals(77, offsets.size());
        assertTrue(offsets.contains(new NeptuneFreezeFootprint.Offset(0, 8)));
        assertTrue(offsets.contains(new NeptuneFreezeFootprint.Offset(3, 8)));
        assertTrue(offsets.contains(new NeptuneFreezeFootprint.Offset(0, -2)));
        assertFalse(offsets.contains(new NeptuneFreezeFootprint.Offset(0, 9)));
        assertFalse(offsets.contains(new NeptuneFreezeFootprint.Offset(4, 0)));
    }

    @Test
    void diagonalPlatformStopsAtSixDiagonalSteps() {
        Set<NeptuneFreezeFootprint.Offset> offsets =
                NeptuneFreezeFootprint.offsets(45.0F, 8, 6, 2, 3);

        assertTrue(offsets.contains(new NeptuneFreezeFootprint.Offset(-6, 6)));
        assertFalse(offsets.contains(new NeptuneFreezeFootprint.Offset(-7, 7)));
        assertTrue(offsets.contains(new NeptuneFreezeFootprint.Offset(2, -2)));
        assertFalse(offsets.contains(new NeptuneFreezeFootprint.Offset(3, -3)));
    }

    @Test
    void yawWrapsAcrossAllEquivalentSouthHeadings() {
        assertEquals(
                NeptuneFreezeFootprint.offsets(0.0F, 8, 6, 2, 3),
                NeptuneFreezeFootprint.offsets(360.0F, 8, 6, 2, 3));
    }
}
