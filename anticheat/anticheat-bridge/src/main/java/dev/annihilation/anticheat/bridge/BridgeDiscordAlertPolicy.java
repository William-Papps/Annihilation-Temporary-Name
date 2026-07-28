package dev.annihilation.anticheat.bridge;

import dev.annihilation.anticheat.common.evidence.EvidenceFamily;
import dev.annihilation.anticheat.common.evidence.EvidenceSeverity;

final class BridgeDiscordAlertPolicy {
    private BridgeDiscordAlertPolicy() {
    }

    static boolean permits(
            EvidenceSeverity severity,
            EvidenceFamily family,
            double violationLevel,
            BridgeConfiguration.DiscordSettings settings,
            boolean administrativeTest) {
        if (administrativeTest) {
            return true;
        }
        if (!severity.isAtLeast(settings.minimumSeverity())) {
            return false;
        }
        return family != EvidenceFamily.MOVEMENT
                || violationLevel >= settings.movementMinimumScore();
    }
}
