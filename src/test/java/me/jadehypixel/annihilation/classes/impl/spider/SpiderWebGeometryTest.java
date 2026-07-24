package me.jadehypixel.annihilation.classes.impl.spider;

import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpiderWebGeometryTest {
    @Test
    void groundPyramidHasThreeByThreeBaseAndOneApex() {
        List<SpiderWebGeometry.Offset> offsets =
                SpiderWebGeometry.pyramid(BlockFace.UP, 1);

        assertEquals(10, offsets.size());
        assertTrue(offsets.contains(new SpiderWebGeometry.Offset(-1, 0, -1)));
        assertTrue(offsets.contains(new SpiderWebGeometry.Offset(1, 0, 1)));
        assertTrue(offsets.contains(new SpiderWebGeometry.Offset(0, 1, 0)));
    }

    @Test
    void sidePyramidRotatesItsBaseOntoTheWall() {
        List<SpiderWebGeometry.Offset> offsets =
                SpiderWebGeometry.pyramid(BlockFace.WEST, 1);

        assertEquals(10, offsets.size());
        assertTrue(offsets.contains(new SpiderWebGeometry.Offset(0, -1, -1)));
        assertTrue(offsets.contains(new SpiderWebGeometry.Offset(0, 1, 1)));
        assertTrue(offsets.contains(new SpiderWebGeometry.Offset(-1, 0, 0)));
    }

    @Test
    void behindUsesMinecraftYawConvention() {
        assertEquals(new SpiderWebGeometry.Offset(0, 0, -2),
                SpiderWebGeometry.behind(0.0F, 2));
        assertEquals(new SpiderWebGeometry.Offset(2, 0, 0),
                SpiderWebGeometry.behind(90.0F, 2));
        assertEquals(BlockFace.WEST,
                SpiderWebGeometry.impactFaceFromVelocity(2.0D, 0.1D, 0.2D));
    }
}
