package me.jadehypixel.annihilation.classes.impl.neptune;

import java.util.stream.IntStream;

/** Evenly distributes Curse of the Sea damage across its published total duration. */
final class NeptuneCurseSchedule {
    private NeptuneCurseSchedule() {
    }

    static int[] pulseTicks(int durationTicks, int pulseCount) {
        if (durationTicks <= 0 || pulseCount <= 0) {
            throw new IllegalArgumentException("Duration and pulse count must be positive");
        }
        return IntStream.rangeClosed(1, pulseCount)
                .map(pulse -> Math.max(1, (int) Math.round(
                        durationTicks * (double) pulse / pulseCount)))
                .toArray();
    }
}
