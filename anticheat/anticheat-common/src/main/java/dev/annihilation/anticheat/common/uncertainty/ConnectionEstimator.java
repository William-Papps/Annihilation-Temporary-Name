package dev.annihilation.anticheat.common.uncertainty;

import java.util.ArrayList;
import java.util.List;

public final class ConnectionEstimator {
    private static final double NANOS_PER_MILLISECOND = 1_000_000.0D;
    private long lastMovementNanos = -1L;
    private double meanIntervalMillis = 50.0D;
    private double jitterMillis;
    private double acknowledgementRttMillis;
    private int qualitativePingMillis = -1;
    private int burstCount;

    public synchronized void observeMovement(long receivedNanos) {
        if (lastMovementNanos >= 0L) {
            double interval = Math.max(0.0D, (receivedNanos - lastMovementNanos) / NANOS_PER_MILLISECOND);
            double delta = Math.abs(interval - meanIntervalMillis);
            meanIntervalMillis = meanIntervalMillis * 0.9D + interval * 0.1D;
            jitterMillis = jitterMillis * 0.8D + delta * 0.2D;
            burstCount = interval < 2.0D ? Math.min(100, burstCount + 1) : Math.max(0, burstCount - 1);
        }
        lastMovementNanos = receivedNanos;
    }

    public synchronized void observeAcknowledgementRtt(long sentNanos, long receivedNanos) {
        if (receivedNanos < sentNanos) {
            return;
        }
        double sample = (receivedNanos - sentNanos) / NANOS_PER_MILLISECOND;
        acknowledgementRttMillis = acknowledgementRttMillis == 0.0D
                ? sample : acknowledgementRttMillis * 0.8D + sample * 0.2D;
    }

    public synchronized void qualitativePing(int pingMillis) {
        qualitativePingMillis = Math.max(-1, pingMillis);
    }

    public synchronized ConnectionUncertainty snapshot(TickHealthSnapshot tickHealth,
                                                       boolean transition, boolean forceAmbiguity) {
        List<String> reasons = new ArrayList<>();
        double score = 0.0D;
        if (jitterMillis > 15.0D) {
            score += Math.min(0.3D, jitterMillis / 200.0D);
            reasons.add("connection-jitter");
        }
        if (burstCount >= 3) {
            score += 0.2D;
            reasons.add("packet-burst");
        }
        if (tickHealth.degraded()) {
            score += 0.35D;
            reasons.add("server-tick-degraded");
        }
        if (transition) {
            score += 0.5D;
            reasons.add("lifecycle-transition");
        }
        if (forceAmbiguity) {
            score += 0.35D;
            reasons.add("external-force-ambiguity");
        }
        return new ConnectionUncertainty(Math.min(1.0D, score), acknowledgementRttMillis,
                jitterMillis, qualitativePingMillis, reasons);
    }
}
