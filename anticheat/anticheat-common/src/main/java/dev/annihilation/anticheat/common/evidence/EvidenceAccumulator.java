package dev.annihilation.anticheat.common.evidence;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.check.CheckResult;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public final class EvidenceAccumulator {
    private final EvidencePolicy policy;
    private final Supplier<UUID> identifiers;
    private final Map<Key, Window> windows = new ConcurrentHashMap<>();

    public EvidenceAccumulator(EvidencePolicy policy) {
        this(policy, UUID::randomUUID);
    }

    public EvidenceAccumulator(EvidencePolicy policy, Supplier<UUID> identifiers) {
        this.policy = Objects.requireNonNull(policy, "policy");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers");
    }

    public ShadowEvidence accumulate(EvidenceRecord finding, PlayerContextSnapshot context,
                                     ReplayId replayId, CheckMaturity maturity, EvidenceFamily family,
                                     String velocityState, String teleportState) {
        return accumulate(finding, context, replayId, maturity, family, velocityState, teleportState,
                "legacy-custom", "0.1.0", "not available");
    }

    public ShadowEvidence accumulate(EvidenceRecord finding, PlayerContextSnapshot context,
                                     ReplayId replayId, CheckMaturity maturity, EvidenceFamily family,
                                     String velocityState, String teleportState, String engineName,
                                     String engineVersion, String rawVerbose) {
        Objects.requireNonNull(finding, "finding");
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(replayId, "replayId");
        Objects.requireNonNull(maturity, "maturity");
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(engineName, "engineName");
        Objects.requireNonNull(engineVersion, "engineVersion");
        Objects.requireNonNull(rawVerbose, "rawVerbose");
        if (finding.result() != CheckResult.SUSPICIOUS && finding.result() != CheckResult.INVALID) {
            throw new IllegalArgumentException("only suspicious or invalid findings accumulate");
        }
        double contribution = contribution(finding);
        Key key = new Key(finding.player(), finding.checkId());
        Window window = windows.computeIfAbsent(key, ignored -> new Window());
        Snapshot accumulated = window.add(finding.timestamp(), contribution, policy.halfLife());
        EvidenceSeverity severity = severity(accumulated.score());
        double confidence = Math.min(0.99D, 0.35D + (accumulated.score() / policy.criticalScore()) * 0.64D);
        return new ShadowEvidence(new EvidenceId("E-" + compact(identifiers.get())), replayId,
                finding, maturity, family, severity, confidence, accumulated.score(), contribution, accumulated.count(),
                context, velocityState, teleportState, engineName, engineVersion, rawVerbose);
    }

    public double violationLevel(PlayerKey player, String checkId, Instant now) {
        Window window = windows.get(new Key(Objects.requireNonNull(player, "player"),
                Objects.requireNonNull(checkId, "checkId")));
        return window == null ? 0.0D : window.scoreAt(Objects.requireNonNull(now, "now"), policy.halfLife());
    }

    private double contribution(EvidenceRecord finding) {
        double base = finding.result() == CheckResult.INVALID ? 4.0D : 1.0D;
        double residualFactor = Math.min(4.0D, finding.residual() * 4.0D);
        return (base + residualFactor) * Math.max(0.1D, 1.0D - finding.uncertainty());
    }

    private EvidenceSeverity severity(double score) {
        if (score >= policy.criticalScore()) {
            return EvidenceSeverity.CRITICAL;
        }
        if (score >= policy.highScore()) {
            return EvidenceSeverity.HIGH;
        }
        if (score >= policy.mediumScore()) {
            return EvidenceSeverity.MEDIUM;
        }
        return EvidenceSeverity.LOW;
    }

    private static String compact(UUID id) {
        return id.toString().replace("-", "").substring(0, 16).toUpperCase(java.util.Locale.ROOT);
    }

    private record Key(PlayerKey player, String checkId) {
        private Key {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(checkId, "checkId");
        }
    }

    private static final class Window {
        private Instant last;
        private double score;
        private long count;

        private synchronized Snapshot add(Instant timestamp, double contribution, Duration halfLife) {
            score = decayed(timestamp, halfLife) + contribution;
            last = timestamp;
            count++;
            return new Snapshot(score, count);
        }

        private synchronized double scoreAt(Instant timestamp, Duration halfLife) {
            return decayed(timestamp, halfLife);
        }

        private double decayed(Instant timestamp, Duration halfLife) {
            if (last == null || !timestamp.isAfter(last)) {
                return score;
            }
            double elapsed = Duration.between(last, timestamp).toNanos() / 1_000_000_000.0D;
            double halfLifeSeconds = halfLife.toNanos() / 1_000_000_000.0D;
            return score * Math.pow(0.5D, elapsed / halfLifeSeconds);
        }
    }

    private record Snapshot(double score, long count) {
    }
}
