package me.jadehypixel.annihilation.classes.impl.acrobat;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AcrobatPhysicsTest {
    @Test
    void launchFollowsPitchWithoutMutatingTheLookVector() {
        Vector look = new Vector(3.0D, 4.0D, 0.0D);

        Vector velocity = AcrobatPhysics.launchVelocity(look, 2.0D, 1.0D);

        assertEquals(new Vector(1.2D, 1.0D, 0.0D), velocity);
        assertEquals(new Vector(3.0D, 4.0D, 0.0D), look);
        assertEquals(new Vector(0.0D, 1.0D, 0.0D),
                AcrobatPhysics.launchVelocity(new Vector(0.0D, 1.0D, 0.0D), 2.0D, 1.0D));
    }

    @Test
    void oneVerticalVelocityRisesApproximatelySixBlocks() {
        double velocity = AcrobatPhysics.launchVelocity(
                new Vector(1.0D, 0.0D, 0.0D), 1.0D, 1.0D).getY();
        double height = 0.0D;
        while (velocity > 0.0D) {
            height += velocity;
            velocity = (velocity - 0.08D) * 0.98D;
        }

        assertEquals(5.92D, height, 0.01D);
    }

    @Test
    void rejectsInvalidVelocityValues() {
        assertThrows(IllegalArgumentException.class,
                () -> AcrobatPhysics.launchVelocity(new Vector(), -0.1D, 1.0D));
        assertThrows(IllegalArgumentException.class,
                () -> AcrobatPhysics.launchVelocity(new Vector(), 1.0D, Double.NaN));
    }
}
