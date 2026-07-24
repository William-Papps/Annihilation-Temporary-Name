package me.jadehypixel.annihilation.classes.impl.miner;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinerProgressTest {
    @Test
    void firstMinedOreAwardsImmediatelyAndReceivedOutputDrivesTheInterval() {
        MinerProgress progress = new MinerProgress();
        assertFalse(progress.firstOreMined());

        assertEquals(1, progress.recordOre(3, 16));
        assertTrue(progress.firstOreMined());
        assertEquals(3, progress.resourcesReceived());
        assertEquals(0, progress.recordOre(12, 16));
        assertEquals(1, progress.recordOre(1, 16));
        assertEquals(16, progress.resourcesReceived());
    }

    @Test
    void oneLargeDeliveryCanCrossMoreThanOneConfiguredInterval() {
        MinerProgress progress = new MinerProgress();
        assertEquals(3, progress.recordOre(32, 16));
    }

    @Test
    void validatesInputs() {
        MinerProgress progress = new MinerProgress();
        assertThrows(IllegalArgumentException.class, () -> progress.recordOre(-1, 16));
        assertThrows(IllegalArgumentException.class, () -> progress.recordOre(1, 0));
    }
}
