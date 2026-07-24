package me.jadehypixel.annihilation.classes.impl.scout;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoutGrapplePhysicsTest {
    private static final ScoutPhysicsSettings SETTINGS = new ScoutPhysicsSettings(
            0.28D, 0.04D, 0.0167D, 0.15D, 0.5D, 2.5D);

    @Test
    void aHigherHookProducesAStrongerVerticalLaunch() {
        Vector level = ScoutGrapplePhysics.launchVelocity(
                new Vector(0.0D, 64.0D, 0.0D),
                new Vector(10.0D, 64.0D, 0.0D),
                new Vector(),
                SETTINGS);
        Vector high = ScoutGrapplePhysics.launchVelocity(
                new Vector(0.0D, 64.0D, 0.0D),
                new Vector(10.0D, 72.0D, 0.0D),
                new Vector(),
                SETTINGS);

        assertTrue(high.getY() > level.getY());
    }

    @Test
    void appliesOwnerCalibratedVectorFormula() {
        Vector result = ScoutGrapplePhysics.launchVelocity(
                new Vector(0.0D, 64.0D, 0.0D),
                new Vector(2.0D, 65.0D, 0.0D),
                new Vector(0.0D, 0.0D, 1.0D),
                SETTINGS);

        assertEquals(0.56D, result.getX(), 0.000_001D);
        assertEquals(0.04D + Math.sqrt(5.0D) * 0.0167D + 0.15D,
                result.getY(), 0.000_001D);
        assertEquals(0.5D, result.getZ(), 0.000_001D);
    }

    @Test
    void existingMomentumIsBlendedWithoutMutatingTheInput() {
        Vector existing = new Vector(0.0D, 0.0D, 1.0D);

        Vector result = ScoutGrapplePhysics.launchVelocity(
                new Vector(0.0D, 64.0D, 0.0D),
                new Vector(10.0D, 64.0D, 0.0D),
                existing,
                SETTINGS);

        assertTrue(result.getX() > 0.0D);
        assertTrue(result.getZ() > 0.0D);
        assertTrue(existing.equals(new Vector(0.0D, 0.0D, 1.0D)));
    }

    @Test
    void closeTerrainContactStillProducesLift() {
        Vector result = ScoutGrapplePhysics.launchVelocity(
                new Vector(0.0D, 64.0D, 0.0D),
                new Vector(0.0D, 64.0D, 0.0D),
                new Vector(),
                SETTINGS);

        assertEquals(0.15D, result.getY(), 0.000_001D);
    }

    @Test
    void clampsLongPullsToConfiguredMaximumSpeed() {
        Vector result = ScoutGrapplePhysics.launchVelocity(
                new Vector(),
                new Vector(100.0D, 100.0D, 100.0D),
                new Vector(5.0D, 5.0D, 5.0D),
                SETTINGS);

        assertEquals(2.5D, result.length(), 0.000_001D);
    }
}
