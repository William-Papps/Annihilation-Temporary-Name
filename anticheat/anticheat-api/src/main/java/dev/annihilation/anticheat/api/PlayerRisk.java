package dev.annihilation.anticheat.api;

import java.util.List;
import java.util.Objects;

public record PlayerRisk(double suspicion, int evidenceCount, boolean degraded, List<String> reasons) {
    public PlayerRisk {
        if (!Double.isFinite(suspicion) || suspicion < 0.0D || suspicion > 1.0D || evidenceCount < 0) {
            throw new IllegalArgumentException("invalid player risk values");
        }
        reasons = List.copyOf(Objects.requireNonNull(reasons, "reasons"));
    }

    public static PlayerRisk clear() {
        return new PlayerRisk(0.0D, 0, false, List.of());
    }
}
