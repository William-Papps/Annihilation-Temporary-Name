package dev.annihilation.anticheat.bridge;

import dev.annihilation.anticheat.common.evidence.EvidenceFamily;

enum DetectionFamily {
    MOVEMENT(EvidenceFamily.MOVEMENT),
    REACH(EvidenceFamily.COMBAT),
    FAST_BREAK(EvidenceFamily.MINING);

    private final EvidenceFamily evidenceFamily;

    DetectionFamily(EvidenceFamily evidenceFamily) {
        this.evidenceFamily = evidenceFamily;
    }

    EvidenceFamily evidenceFamily() {
        return evidenceFamily;
    }
}
