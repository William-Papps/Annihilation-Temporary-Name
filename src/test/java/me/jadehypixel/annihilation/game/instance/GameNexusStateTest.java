package me.jadehypixel.annihilation.game.instance;

import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GameNexusStateTest {
    @Test
    void repairMayRaiseLivingNexusAboveStartingHealth() {
        GameNexusState nexuses = new GameNexusState(Set.of(TeamId.RED), 75);

        assertEquals(1, nexuses.repair(TeamId.RED, 1));
        assertEquals(76, nexuses.require(TeamId.RED).currentHealth());
        assertEquals(75, nexuses.require(TeamId.RED).startingHealth());
    }

    @Test
    void repairSaturatesAtIntegerMaximumWithoutOverflow() {
        GameNexusState nexuses = new GameNexusState(Set.of(TeamId.RED), 75);
        nexuses.setCurrentHealth(TeamId.RED, Integer.MAX_VALUE - 1);

        assertEquals(1, nexuses.repair(TeamId.RED, 10));
        assertEquals(Integer.MAX_VALUE,
                nexuses.require(TeamId.RED).currentHealth());
    }
}
