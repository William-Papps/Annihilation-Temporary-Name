package me.jadehypixel.annihilation.classes.cooldown;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CooldownDisplayTest {
    @Test
    void roundsUpSoFeedbackNeverClaimsReadyEarly() {
        CooldownFormatter display = new CooldownFormatter();

        assertEquals("0.0s", display.remainingText(Duration.ZERO));
        assertEquals("0.1s", display.remainingText(Duration.ofMillis(1)));
        assertEquals("1.1s", display.remainingText(Duration.ofMillis(1_001)));
    }

    @Test
    void rejectsNegativeRemainingTime() {
        assertThrows(IllegalArgumentException.class,
                () -> new CooldownFormatter().remainingText(Duration.ofMillis(-1)));
    }
}
