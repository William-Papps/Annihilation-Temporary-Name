package me.jadehypixel.annihilation.classes.impl.scout;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoutGrapplePhysicsTest {
    @Test
    void aHigherHookProducesAStrongerVerticalLaunch() {
        Vector level = ScoutGrapplePhysics.launchVelocity(
                new Vector(0.0D, 64.0D, 0.0D),
                new Vector(10.0D, 64.0D, 0.0D),
                new Vector()).orElseThrow();
        Vector high = ScoutGrapplePhysics.launchVelocity(
                new Vector(0.0D, 64.0D, 0.0D),
                new Vector(10.0D, 72.0D, 0.0D),
                new Vector()).orElseThrow();

        assertTrue(high.getY() > level.getY());
    }

    @Test
    void existingMomentumIsBlendedWithoutMutatingTheInput() {
        Vector existing = new Vector(0.0D, 0.0D, 1.0D);

        Vector result = ScoutGrapplePhysics.launchVelocity(
                new Vector(0.0D, 64.0D, 0.0D),
                new Vector(10.0D, 64.0D, 0.0D),
                existing).orElseThrow();

        assertTrue(result.getX() > 0.0D);
        assertTrue(result.getZ() > 0.0D);
        assertTrue(existing.equals(new Vector(0.0D, 0.0D, 1.0D)));
    }
}
