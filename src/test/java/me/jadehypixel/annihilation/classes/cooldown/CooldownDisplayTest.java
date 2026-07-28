package me.jadehypixel.annihilation.classes.cooldown;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CooldownDisplayTest {
    @Test
    void roundsUpSoFeedbackNeverClaimsReadyEarly() {
        CooldownFormatter display = new CooldownFormatter();

        assertEquals("0s", display.remainingText(Duration.ZERO));
        assertEquals("1s", display.remainingText(Duration.ofMillis(1)));
        assertEquals("2s", display.remainingText(Duration.ofMillis(1_001)));
        assertEquals("20s", display.remainingText(Duration.ofMillis(19_200)));
    }

    @Test
    void rejectsNegativeRemainingTime() {
        assertThrows(IllegalArgumentException.class,
                () -> new CooldownFormatter().remainingText(Duration.ofMillis(-1)));
    }
}
