package dev.annihilation.anticheat.bridge;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.annihilation.anticheat.common.evidence.EvidenceFamily;
import dev.annihilation.anticheat.common.evidence.EvidenceSeverity;
import org.junit.jupiter.api.Test;

class BridgeDiscordAlertPolicyTest {
    private static final BridgeConfiguration.DiscordSettings SETTINGS =
            new BridgeConfiguration.DiscordSettings(
                    true, "", EvidenceSeverity.MEDIUM, 16.0D,
                    32, 12, false, "", "127.0.0.1", 8_766,
                    "01234567890123456789012345678901", "feed-secret.key");

    @Test
    void rejectsRealAlertsBelowTheConfiguredSeverity() {
        assertFalse(BridgeDiscordAlertPolicy.permits(
                EvidenceSeverity.LOW, EvidenceFamily.COMBAT, 20.0D,
                SETTINGS, false));
    }

    @Test
    void requiresSustainedAccumulatedEvidenceForMovementOnly() {
        assertFalse(BridgeDiscordAlertPolicy.permits(
                EvidenceSeverity.MEDIUM, EvidenceFamily.MOVEMENT, 15.99D,
                SETTINGS, false));
        assertTrue(BridgeDiscordAlertPolicy.permits(
                EvidenceSeverity.MEDIUM, EvidenceFamily.MOVEMENT, 16.0D,
                SETTINGS, false));
        assertTrue(BridgeDiscordAlertPolicy.permits(
                EvidenceSeverity.MEDIUM, EvidenceFamily.MINING, 1.0D,
                SETTINGS, false));
    }

    @Test
    void allowsAnAdministrativePipelineTestAtAnySeverity() {
        assertTrue(BridgeDiscordAlertPolicy.permits(
                EvidenceSeverity.LOW, EvidenceFamily.MOVEMENT, 1.0D,
                SETTINGS, true));
    }
}
