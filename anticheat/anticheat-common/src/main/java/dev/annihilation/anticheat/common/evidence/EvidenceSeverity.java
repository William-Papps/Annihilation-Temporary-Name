package dev.annihilation.anticheat.common.evidence;

public enum EvidenceSeverity {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL;

    public boolean isAtLeast(EvidenceSeverity minimum) {
        return ordinal() >= minimum.ordinal();
    }
}
