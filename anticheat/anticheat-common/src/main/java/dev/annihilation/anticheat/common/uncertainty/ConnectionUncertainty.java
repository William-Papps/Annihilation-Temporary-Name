package dev.annihilation.anticheat.common.uncertainty;

import java.util.List;
import java.util.Objects;

public record ConnectionUncertainty(double score, double acknowledgementRttMillis, double jitterMillis,
                                    int qualitativePingMillis, List<String> reasons) {
    public ConnectionUncertainty {
        if (!Double.isFinite(score) || score < 0.0D || score > 1.0D
                || !Double.isFinite(acknowledgementRttMillis) || acknowledgementRttMillis < 0.0D
                || !Double.isFinite(jitterMillis) || jitterMillis < 0.0D || qualitativePingMillis < -1) {
            throw new IllegalArgumentException("invalid uncertainty values");
        }
        reasons = List.copyOf(Objects.requireNonNull(reasons, "reasons"));
    }

    public static ConnectionUncertainty certain() {
        return new ConnectionUncertainty(0.0D, 0.0D, 0.0D, -1, List.of());
    }
}
