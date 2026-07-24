package me.jadehypixel.annihilation.classes.impl.scout;

import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoutGrappleSurfaceRulesTest {
    private static final BoundingBox FULL_CUBE =
            new BoundingBox(10.0D, 64.0D, 20.0D, 11.0D, 65.0D, 21.0D);

    @Test
    void fullCubesAllowTopAndBottomButRejectVerticalSides() {
        List<BoundingBox> cube = List.of(FULL_CUBE);

        assertTrue(ScoutGrappleSurfaceRules.allowsContact(
                10.5D, 65.01D, 20.5D, cube));
        assertTrue(ScoutGrappleSurfaceRules.allowsContact(
                10.5D, 63.99D, 20.5D, cube));
        assertFalse(ScoutGrappleSurfaceRules.allowsContact(
                9.99D, 64.5D, 20.5D, cube));
        assertFalse(ScoutGrappleSurfaceRules.allowsContact(
                10.5D, 64.5D, 21.01D, cube));
    }

    @Test
    void partialCollisionShapesAllowSideContacts() {
        List<BoundingBox> fenceShape = List.of(
                new BoundingBox(10.375D, 64.0D, 20.375D, 10.625D, 65.5D, 20.625D));

        assertFalse(ScoutGrappleSurfaceRules.isFullCube(fenceShape));
        assertTrue(ScoutGrappleSurfaceRules.allowsContact(
                10.36D, 64.5D, 20.5D, fenceShape));
    }

    @Test
    void distanceUsesTheActualCollisionShape() {
        BoundingBox fencePost =
                new BoundingBox(10.375D, 64.0D, 20.375D, 10.625D, 65.5D, 20.625D);

        assertTrue(ScoutGrappleSurfaceRules.distanceSquared(
                10.36D, 64.5D, 20.5D, fencePost) < 0.001D);
        assertTrue(ScoutGrappleSurfaceRules.distanceSquared(
                10.0D, 64.5D, 20.0D, fencePost) > 0.25D);
    }
}
