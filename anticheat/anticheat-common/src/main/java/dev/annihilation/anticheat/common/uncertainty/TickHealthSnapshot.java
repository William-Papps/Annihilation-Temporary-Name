package dev.annihilation.anticheat.common.uncertainty;

public record TickHealthSnapshot(long tick, double lastTickMillis, double averageTickMillis,
                                 int packetBacklog, boolean degraded) {
    public TickHealthSnapshot {
        if (tick < 0L || !Double.isFinite(lastTickMillis) || lastTickMillis < 0.0D
                || !Double.isFinite(averageTickMillis) || averageTickMillis < 0.0D
                || packetBacklog < 0) {
            throw new IllegalArgumentException("invalid tick health values");
        }
    }

    public static TickHealthSnapshot healthy(long tick) {
        return new TickHealthSnapshot(tick, 50.0D, 50.0D, 0, false);
    }
}
