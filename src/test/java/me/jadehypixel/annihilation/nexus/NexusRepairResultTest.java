package me.jadehypixel.annihilation.nexus;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NexusRepairResultTest {
    @Test
    void reportsSuccessfulAndUnchangedRepairs() {
        NexusRepairResult repaired = new NexusRepairResult(75, 76);
        NexusRepairResult unchanged = new NexusRepairResult(0, 0);

        assertTrue(repaired.repaired());
        assertEquals(1, repaired.repairedAmount());
        assertFalse(unchanged.repaired());
        assertEquals(0, unchanged.repairedAmount());
    }

    @Test
    void rejectsHealthReduction() {
        assertThrows(IllegalArgumentException.class,
                () -> new NexusRepairResult(75, 74));
    }
}
