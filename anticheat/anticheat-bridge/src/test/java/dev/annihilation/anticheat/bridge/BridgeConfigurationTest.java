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
    void bundledConfigurationIsObservationOnlyAndUsesDefensivePermissions()
            throws Exception {
        try (var stream = getClass().getResourceAsStream("/config.yml")) {
            assertNotNull(stream);
            String bundled = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(bundled.contains("observation-only: true"));
            assertTrue(bundled.contains("discord:\n  enabled: false"));
            assertTrue(!bundled.toLowerCase(java.util.Locale.ROOT)
                    .contains("punishment-command"));
        }
        assertEquals("grim.nosetback",
                ObservationSafetyListener.NO_SETBACK_PERMISSION);
        assertEquals("grim.nomodifypacket",
                ObservationSafetyListener.NO_PACKET_MODIFICATION_PERMISSION);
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
        current.set("observation-only", true);
        current.set("config-version", 1);
        assertTrue(!BridgeConfigurationService.isLegacyConfiguration(current));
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
                new BridgeConfiguration.PermissionSettings(
                        "ac.alerts", "ac.verbose", "ac.inspect", "ac.admin"));
    }
}
