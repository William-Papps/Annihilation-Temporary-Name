package me.jadehypixel.annihilation.presentation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ServerPresentationSettingsTest {
    @Test
    void trimsExplicitPublicIdentity() {
        ServerPresentationSettings settings =
                new ServerPresentationSettings(
                        "  ANNI HEAVEN  ", "  play.anni.example  ");

        assertEquals("ANNI HEAVEN", settings.displayName());
        assertEquals("play.anni.example", settings.displayAddress());
    }

    @Test
    void rejectsMissingOrUnsafePresentationValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new ServerPresentationSettings(" ", "play.example"));
        assertThrows(IllegalArgumentException.class,
                () -> new ServerPresentationSettings(
                        "ANNI", "play.example\nbackend.internal"));
        assertThrows(IllegalArgumentException.class,
                () -> new ServerPresentationSettings(
                        "ANNI", "x".repeat(65)));
    }
}
