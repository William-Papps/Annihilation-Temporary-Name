package dev.annihilation.anticheat.common.evidence;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.check.CheckResult;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/** Independent bounded evidence histories for movement, combat, mining, and packet invariants. */
public final class FamilyEvidenceProfileRepository {
    private static final int RECENT_WINDOW = 32;
    private final EvidencePolicy policy;
    private final Map<Key, MutableProfile> profiles = new ConcurrentHashMap<>();

    public FamilyEvidenceProfileRepository(EvidencePolicy policy) {
        this.policy = Objects.requireNonNull(policy, "policy");
    }

    public FamilyEvidenceProfile observe(PlayerKey player, EvidenceFamily family, String checkId,
                                         CheckResult result, Instant timestamp, double residual,
                                         double uncertainty) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(checkId, "checkId");
        Objects.requireNonNull(result, "result");
        if (!Double.isFinite(residual) || residual < 0.0D || !Double.isFinite(uncertainty)
                || uncertainty < 0.0D || uncertainty > 1.0D) {
            throw new IllegalArgumentException("invalid profile observation");
        }
        return profiles.computeIfAbsent(new Key(player, family), ignored -> new MutableProfile())
                .observe(family, checkId, result, timestamp, residual, uncertainty, policy);
    }

    public List<FamilyEvidenceProfile> profiles(PlayerKey player, Instant now) {
        return profiles.entrySet().stream().filter(entry -> entry.getKey().player.equals(player))
                .map(entry -> entry.getValue().snapshot(entry.getKey().family, now, policy))
                .sorted(Comparator.comparing(profile -> profile.family().name())).toList();
    }

    public void clear(PlayerKey player) {
        profiles.keySet().removeIf(key -> key.player.equals(player));
    }

    private record Key(PlayerKey player, EvidenceFamily family) { }

    private static final class MutableProfile {
        private final ArrayDeque<Boolean> recent = new ArrayDeque<>();
        private long observations;
        private long suspicious;
        private long invalid;
        private long inconclusive;
        private long valid;
        private int repetition;
        private String repeatedCheck;
        private Instant last;
        private double score;

        private synchronized FamilyEvidenceProfile observe(EvidenceFamily family, String checkId,
                                                           CheckResult result, Instant timestamp,
                                                           double residual, double uncertainty,
                                                           EvidencePolicy policy) {
            score = decayed(timestamp, policy.halfLife());
            observations++;
            boolean adverse = result == CheckResult.SUSPICIOUS || result == CheckResult.INVALID;
            switch (result) {
                case SUSPICIOUS -> suspicious++;
                case INVALID -> invalid++;
                case INCONCLUSIVE -> inconclusive++;
                case VALID, EXEMPT -> valid++;
            }
            if (adverse) {
                repetition = checkId.equals(repeatedCheck) ? repetition + 1 : 1;
                repeatedCheck = checkId;
                double base = result == CheckResult.INVALID ? 4.0D : 1.0D;
                score += (base + Math.min(4.0D, residual * 4.0D)) * Math.max(0.1D, 1.0D - uncertainty);
            } else if (result == CheckResult.VALID || result == CheckResult.EXEMPT) {
                repetition = 0;
                repeatedCheck = null;
            }
            recent.addLast(adverse);
            if (recent.size() > RECENT_WINDOW) recent.removeFirst();
            last = timestamp;
            return snapshot(family, timestamp, policy);
        }

        private synchronized FamilyEvidenceProfile snapshot(EvidenceFamily family, Instant now,
                                                            EvidencePolicy policy) {
            double current = decayed(now, policy.halfLife());
            long adverse = recent.stream().filter(Boolean::booleanValue).count();
            double consistency = recent.isEmpty() ? 0.0D : (double) adverse / recent.size();
            EvidenceSeverity severity = current >= policy.criticalScore() ? EvidenceSeverity.CRITICAL
                    : current >= policy.highScore() ? EvidenceSeverity.HIGH
                    : current >= policy.mediumScore() ? EvidenceSeverity.MEDIUM : EvidenceSeverity.LOW;
            double confidence = Math.min(0.99D, consistency * 0.45D
                    + Math.min(1.0D, current / policy.criticalScore()) * 0.54D);
            return new FamilyEvidenceProfile(family, observations, suspicious, invalid, inconclusive,
                    valid, repetition, confidence, severity, current, consistency);
        }

        private double decayed(Instant now, Duration halfLife) {
            if (last == null || !now.isAfter(last)) return score;
            double elapsed = Duration.between(last, now).toNanos() / 1_000_000_000.0D;
            double halfLifeSeconds = halfLife.toNanos() / 1_000_000_000.0D;
            return score * Math.pow(0.5D, elapsed / halfLifeSeconds);
        }
    }
}
