package dev.annihilation.anticheat.common.evidence;

public enum CheckMaturity {
    EXPERIMENTAL,
    SHADOW_VALIDATED,
    ENFORCEMENT_ELIGIBLE;

    public boolean permitsOrdinaryAlerts() {
        return this == SHADOW_VALIDATED || this == ENFORCEMENT_ELIGIBLE;
    }
}
