package dev.annihilation.anticheat.checks;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.EvidenceRecord;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public final class TimerCheck {
    public static final String CHECK_ID = "movement_timer_sustained_1_21_11";
    public static final int CHECK_VERSION = 1;
    private static final long WINDOW_NANOS = 5_000_000_000L;
    private static final long EVIDENCE_COOLDOWN_NANOS = 5_000_000_000L;
    private static final double SUSPICIOUS_PACKETS_PER_SECOND = 21.5D;
    private static final double INVALID_PACKETS_PER_SECOND = 26.0D;
    private final Map<PlayerKey, Window> windows = new ConcurrentHashMap<>();

    public CheckEvaluation evaluate(MovementObservation observation, PlayerStateSnapshot snapshot,
                                    Instant timestamp, PlayerContextSnapshot context) {
        Objects.requireNonNull(observation, "observation");
        Objects.requireNonNull(snapshot, "snapshot");
        if (snapshot.transition() || snapshot.tickHealth().degraded() || snapshot.uncertainty().score() >= 0.35D) {
            windows.remove(snapshot.player());
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        Window window = windows.computeIfAbsent(snapshot.player(), ignored -> new Window());
        Rate rate = window.observe(observation.receivedNanos());
        if (rate.durationNanos() < WINDOW_NANOS * 9L / 10L || rate.samples() < 90) {
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        if (rate.packetsPerSecond() <= SUSPICIOUS_PACKETS_PER_SECOND) {
            return CheckEvaluation.withoutEvidence(CheckResult.VALID);
        }
        if (!window.claimEvidence(observation.receivedNanos())) {
            return CheckEvaluation.withoutEvidence(CheckResult.SUSPICIOUS);
        }
        CheckResult result = rate.packetsPerSecond() >= INVALID_PACKETS_PER_SECOND
                ? CheckResult.INVALID : CheckResult.SUSPICIOUS;
        EvidenceRecord evidence = CheckEvidenceFactory.create(snapshot, CHECK_ID, CHECK_VERSION, result,
                timestamp, rate.packetsPerSecond() - 20.0D,
                Map.of("packetsPerSecond", rate.packetsPerSecond(), "samples", (double) rate.samples()),
                Map.of("nominalPacketsPerSecond", 20.0D), context, List.of(),
                "Sustained movement cadence exceeded the native 20 Hz simulation cadence across a five-second window");
        return new CheckEvaluation(result, java.util.Optional.of(evidence));
    }

    public void clear(PlayerKey player) {
        windows.remove(Objects.requireNonNull(player, "player"));
    }

    private static final class Window {
        private final ArrayDeque<Long> samples = new ArrayDeque<>();
        private long lastEvidenceNanos = Long.MIN_VALUE;

        private synchronized Rate observe(long nowNanos) {
            samples.addLast(nowNanos);
            while (!samples.isEmpty() && nowNanos - samples.getFirst() > WINDOW_NANOS) {
                samples.removeFirst();
            }
            if (samples.size() < 2) {
                return new Rate(0.0D, 0L, samples.size());
            }
            long duration = nowNanos - samples.getFirst();
            double rate = (samples.size() - 1) / (duration / 1_000_000_000.0D);
            return new Rate(rate, duration, samples.size());
        }

        private synchronized boolean claimEvidence(long nowNanos) {
            if (lastEvidenceNanos != Long.MIN_VALUE && nowNanos - lastEvidenceNanos < EVIDENCE_COOLDOWN_NANOS) {
                return false;
            }
            lastEvidenceNanos = nowNanos;
            return true;
        }
    }

    private record Rate(double packetsPerSecond, long durationNanos, int samples) {
    }
}
