package dev.annihilation.anticheat.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GrimCheckAllowlistTest {
    @Test
    void mapsOnlyTheThreeExactCheckNames() {
        assertEquals(DetectionFamily.MOVEMENT,
                GrimCheckAllowlist.family("Simulation").orElseThrow());
        assertEquals(DetectionFamily.REACH,
                GrimCheckAllowlist.family(" reach ").orElseThrow());
        assertEquals(DetectionFamily.FAST_BREAK,
                GrimCheckAllowlist.family("FASTBREAK").orElseThrow());

        assertTrue(GrimCheckAllowlist.family("NoFall").isEmpty());
        assertTrue(GrimCheckAllowlist.family("ReachA").isEmpty());
        assertTrue(GrimCheckAllowlist.family("FastBreakExtra").isEmpty());
        assertTrue(GrimCheckAllowlist.family(null).isEmpty());
    }
}
