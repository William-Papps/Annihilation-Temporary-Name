package dev.annihilation.anticheat.bridge;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.annihilation.anticheat.common.evidence.EvidenceSeverity;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.bukkit.configuration.file.YamlConfiguration;

class BridgeConfigurationTest {
    @Test
    void requiresTheExactMilestoneAllowlist() {
        assertDoesNotThrow(() -> configuration(
                Set.of("simulation", "reach", "fastbreak")));
        assertThrows(IllegalArgumentException.class,
                () -> configuration(Set.of("simulation", "reach")));
        assertThrows(IllegalArgumentException.class,
                () -> configuration(
                        Set.of("simulation", "reach", "fastbreak", "nofall")));
    }

    @Test
    void bundledConfigurationDisablesPunishmentsAndUsesDefensivePermissions()
            throws Exception {
        try (var stream = getClass().getResourceAsStream("/config.yml")) {
            assertNotNull(stream);
            String bundled = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(bundled.contains("automatic-punishments: false"));
            assertTrue(bundled.contains("prevention:\n  # Uses Grim's"));
            assertTrue(bundled.contains("duplicate-window-millis: 10000"));
            assertTrue(bundled.contains("per-check-cooldown-millis: 15000"));
            assertTrue(bundled.contains("discord:\n  enabled: false"));
            assertTrue(!bundled.toLowerCase(java.util.Locale.ROOT)
                    .contains("punishment-command"));
        }
        assertEquals("grim.nosetback",
                ObservationSafetyListener.NO_SETBACK_PERMISSION);
        assertEquals("grim.nomodifypacket.",
                ObservationSafetyListener.NO_PACKET_MODIFICATION_PREFIX);
    }

    @Test
    void recognizesOnlyTheKnownLegacyShadowConfiguration() {
        YamlConfiguration legacy = new YamlConfiguration();
        legacy.set("mode", "SHADOW");
        legacy.set("config-version", 2);
        legacy.set("packet-mailbox-capacity", 1_024);
        assertTrue(BridgeConfigurationService.isLegacyConfiguration(legacy));

        YamlConfiguration unsafe = new YamlConfiguration();
        unsafe.set("mode", "ENFORCE");
        unsafe.set("config-version", 2);
        assertTrue(!BridgeConfigurationService.isLegacyConfiguration(unsafe));

        YamlConfiguration current = new YamlConfiguration();
        current.set("automatic-punishments", false);
        current.set("config-version", 2);
        assertTrue(!BridgeConfigurationService.isLegacyConfiguration(current));
    }

    @Test
    void migratesPriorBridgeDefaultsAndPreservesCustomCooldowns() {
        YamlConfiguration defaults = new YamlConfiguration();
        defaults.set("config-version", 1);
        defaults.set("observation-only", true);
        defaults.set("staff-alerts.duplicate-window-millis", 2_500L);
        defaults.set("staff-alerts.per-player-cooldown-millis", 3_000L);
        defaults.set("staff-alerts.per-check-cooldown-millis", 5_000L);

        assertTrue(BridgeConfigurationService.migrateBridgeV1(defaults));
        assertEquals(2, defaults.getInt("config-version"));
        assertTrue(!defaults.contains("observation-only"));
        assertTrue(!defaults.getBoolean("automatic-punishments"));
        assertTrue(defaults.getBoolean("prevention.reach"));
        assertTrue(defaults.getBoolean("prevention.fast-break"));
        assertEquals(10_000L,
                defaults.getLong("staff-alerts.duplicate-window-millis"));
        assertEquals(10_000L,
                defaults.getLong("staff-alerts.per-player-cooldown-millis"));
        assertEquals(15_000L,
                defaults.getLong("staff-alerts.per-check-cooldown-millis"));

        YamlConfiguration custom = new YamlConfiguration();
        custom.set("config-version", 1);
        custom.set("observation-only", true);
        custom.set("staff-alerts.duplicate-window-millis", 7_000L);
        custom.set("staff-alerts.per-player-cooldown-millis", 8_000L);
        custom.set("staff-alerts.per-check-cooldown-millis", 9_000L);

        assertTrue(BridgeConfigurationService.migrateBridgeV1(custom));
        assertEquals(7_000L,
                custom.getLong("staff-alerts.duplicate-window-millis"));
        assertEquals(8_000L,
                custom.getLong("staff-alerts.per-player-cooldown-millis"));
        assertEquals(9_000L,
                custom.getLong("staff-alerts.per-check-cooldown-millis"));
    }

    private static BridgeConfiguration configuration(Set<String> allowlist) {
        return new BridgeConfiguration(
                64,
                32,
                allowlist,
                new BridgeConfiguration.EvidenceSettings(
                        32, 32, 24, Duration.ofMinutes(10),
                        8.0D, 18.0D, 35.0D),
                new BridgeConfiguration.StaffAlertSettings(
                        true, EvidenceSeverity.LOW,
                        Duration.ZERO, Duration.ZERO, Duration.ZERO, false),
                new BridgeConfiguration.DiscordSettings(
                        false, "", EvidenceSeverity.MEDIUM,
                        16.0D, 32, 12, false, "", "127.0.0.1",
                        8_766, "01234567890123456789012345678901",
                        "feed-secret.key"),
                new BridgeConfiguration.PreventionSettings(true, true),
                new BridgeConfiguration.PermissionSettings(
                        "ac.alerts", "ac.verbose", "ac.inspect", "ac.admin"));
    }
}
