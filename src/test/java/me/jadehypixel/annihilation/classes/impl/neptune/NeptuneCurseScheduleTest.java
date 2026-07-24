package me.jadehypixel.annihilation.classes.impl.neptune;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NeptuneCurseScheduleTest {
    @Test
    void spreadsEightPulsesAcrossExactlyEightSeconds() {
        assertArrayEquals(
                new int[]{20, 40, 60, 80, 100, 120, 140, 160},
                NeptuneCurseSchedule.pulseTicks(160, 8));
    }

    @Test
    void rejectsInvalidSchedules() {
        assertThrows(IllegalArgumentException.class,
                () -> NeptuneCurseSchedule.pulseTicks(0, 8));
        assertThrows(IllegalArgumentException.class,
                () -> NeptuneCurseSchedule.pulseTicks(160, 0));
    }
}
