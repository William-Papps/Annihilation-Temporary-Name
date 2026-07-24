package me.jadehypixel.annihilation.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GamePhaseTest {
    @Test
    void capabilitiesMatchOfficialPhaseSummary() {
        assertFalse(GamePhase.PHASE_1.nexusVulnerable());
        assertTrue(GamePhase.PHASE_2.nexusVulnerable());
        assertTrue(GamePhase.PHASE_3.diamondsAndWitchesActive());
        assertTrue(GamePhase.PHASE_4.bossAndPhaseFourShopActive());
        assertEquals(2, GamePhase.PHASE_5.nexusDamage());
        assertTrue(GamePhase.PHASE_5.netheriteSwordAvailable());
    }

    @Test
    void stateMovesForwardWithoutInventingTiming() {
        GamePhaseState state = new GamePhaseState();

        assertTrue(state.current().isEmpty());
        assertEquals(GamePhase.PHASE_1, state.startRound());
        assertEquals(GamePhase.PHASE_2, state.advance().orElseThrow());
        state.set(GamePhase.PHASE_4);
        assertThrows(IllegalArgumentException.class, () -> state.set(GamePhase.PHASE_3));
        assertEquals(GamePhase.PHASE_5, state.advance().orElseThrow());
        assertTrue(state.advance().isEmpty());
        state.endRound();
        assertTrue(state.current().isEmpty());
    }

    @Test
    void cannotAdvanceOutsideARound() {
        assertThrows(IllegalStateException.class, () -> new GamePhaseState().advance());
    }
}
