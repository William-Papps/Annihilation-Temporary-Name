package me.jadehypixel.annihilation.game.hosted;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationFileSpec;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;
import me.jadehypixel.annihilation.config.ReloadCategory;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostedModifierSettingsTest {
    @Test
    void readsValidatedModifierTuning() {
        HostedModifierSettings settings = HostedModifierSettings.from(
                snapshot(3.0D, 45.0D, 2));

        assertTrue(settings.doubleDamageEnabled());
        assertEquals(3.0D, settings.phaseFiveDamageMultiplier());
        assertTrue(settings.bleedEnabled());
        assertEquals(Duration.ofSeconds(45), settings.bleedInterval());
        assertEquals(2, settings.bleedDamage());
    }

    @Test
    void rejectsUnsafeDamageMultipliers() {
        IllegalArgumentException failure = assertThrows(
                IllegalArgumentException.class,
                () -> HostedModifierSettings.from(
                        snapshot(101.0D, 45.0D, 2)));

        assertTrue(failure.getMessage().contains("between 1 and 100"));
    }

    @Test
    void disabledModifiersRemainDisabled() {
        ConfigurationDocument document = document(Map.of(
                "hosted-games", Map.of(
                        "modifiers", Map.of(
                                "double-nexus-damage-phase-5", Map.of(
                                        "enabled-in-creator", false,
                                        "multiplier", 2.0D),
                                "phase-5-nexus-bleed", Map.of(
                                        "enabled-in-creator", false,
                                        "interval-seconds", 120,
                                        "damage", 1)))));
        HostedModifierSettings settings = HostedModifierSettings.from(
                new ConfigurationSnapshot(
                        1L, Instant.EPOCH,
                        Map.of("config.yml", document)));

        assertFalse(settings.doubleDamageEnabled());
        assertFalse(settings.bleedEnabled());
    }

    private static ConfigurationSnapshot snapshot(
            double multiplier,
            double interval,
            int damage
    ) {
        ConfigurationDocument document = document(Map.of(
                "hosted-games", Map.of(
                        "modifiers", Map.of(
                                "double-nexus-damage-phase-5", Map.of(
                                        "enabled-in-creator", true,
                                        "multiplier", multiplier),
                                "phase-5-nexus-bleed", Map.of(
                                        "enabled-in-creator", true,
                                        "interval-seconds", interval,
                                        "damage", damage)))));
        return new ConfigurationSnapshot(
                1L, Instant.EPOCH,
                Map.of("config.yml", document));
    }

    private static ConfigurationDocument document(
            Map<String, Object> root
    ) {
        return new ConfigurationDocument(
                new ConfigurationFileSpec(
                        "config.yml", 9, ReloadCategory.RESTART),
                root);
    }
}
