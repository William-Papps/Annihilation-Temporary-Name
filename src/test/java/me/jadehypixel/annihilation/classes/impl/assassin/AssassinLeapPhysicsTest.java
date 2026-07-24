package me.jadehypixel.annihilation.classes.impl.assassin;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AssassinLeapPhysicsTest {
    @Test
    void horizontalLaunchFollowsLookWithoutMutatingIt() {
        Vector look = new Vector(3.0D, 0.0D, 4.0D);

        Vector launch = AssassinLeapPhysics.launchVelocity(look, 2.1D, 0.65D, 1.1D);

        assertEquals(new Vector(1.26D, 0.65D, 1.68D), launch);
        assertEquals(new Vector(3.0D, 0.0D, 4.0D), look);
    }

    @Test
    void upwardLookAddsVerticalVelocityButDownwardLookDoesNotRemoveTheBase() {
        assertEquals(new Vector(0.0D, 1.75D, 0.0D),
                AssassinLeapPhysics.launchVelocity(
                        new Vector(0.0D, 1.0D, 0.0D), 2.1D, 0.65D, 1.1D));
        assertEquals(new Vector(0.0D, 0.65D, 0.0D),
                AssassinLeapPhysics.launchVelocity(
                        new Vector(0.0D, -1.0D, 0.0D), 2.1D, 0.65D, 1.1D));
    }

    @Test
    void straightUpLaunchRisesApproximatelySixteenBlocks() {
        double velocity = AssassinLeapPhysics.launchVelocity(
                new Vector(0.0D, 1.0D, 0.0D), 2.1D, 0.65D, 1.1D).getY();
        double height = 0.0D;
        while (velocity > 0.0D) {
            height += velocity;
            velocity = (velocity - 0.08D) * 0.98D;
        }

        assertEquals(15.89D, height, 0.02D);
    }

    @Test
    void rejectsInvalidVelocityValues() {
        assertThrows(IllegalArgumentException.class,
                () -> AssassinLeapPhysics.launchVelocity(new Vector(), -0.1D, 1.0D, 1.0D));
        assertThrows(IllegalArgumentException.class,
                () -> AssassinLeapPhysics.launchVelocity(new Vector(), 1.0D, Double.NaN, 1.0D));
    }
}
