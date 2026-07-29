package me.jadehypixel.annihilation.map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class GameWorldStateSnapshotTest {
    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void restoresWeatherThunderAndTimeExactly() {
        var server = MockBukkit.mock();
        WorldMock world = server.addSimpleWorld("instance");
        world.setStorm(false);
        world.setThundering(false);
        world.setTime(6000L);
        world.setWeatherDuration(17);
        world.setThunderDuration(23);
        world.setClearWeatherDuration(31);
        GameWorldStateSnapshot baseline =
                GameWorldStateSnapshot.capture(world);

        world.setStorm(true);
        world.setThundering(true);
        world.setTime(18000L);
        world.setWeatherDuration(100);
        world.setThunderDuration(200);
        world.setClearWeatherDuration(300);
        baseline.restore(world);

        assertFalse(world.hasStorm());
        assertFalse(world.isThundering());
        assertEquals(6000L, world.getTime());
        assertEquals(17, world.getWeatherDuration());
        assertEquals(23, world.getThunderDuration());
        assertEquals(31, world.getClearWeatherDuration());
    }
}
