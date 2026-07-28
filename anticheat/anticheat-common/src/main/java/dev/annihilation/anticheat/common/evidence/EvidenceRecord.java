package dev.annihilation.anticheat.common.evidence;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.check.CheckResult;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record EvidenceRecord(
        PlayerKey player,
        String checkId,
        int checkVersion,
        Instant timestamp,
        long serverTick,
        long packetSequence,
        CheckResult result,
        WorldPosition position,
        Map<String, Double> observed,
        Map<String, Double> legalEnvelope,
        double residual,
        double uncertainty,
        List<String> uncertaintyReasons,
        List<String> trustedActions,
        int qualitativePingMillis,
        double jitterMillis,
        double tickDurationMillis,
        String annihilationClass,
        String matchPhase,
        String explanation) {

    public EvidenceRecord {
        Objects.requireNonNull(player, "player");
        requireText(checkId, "checkId", 96);
        if (checkVersion <= 0 || serverTick < 0L || packetSequence < 0L) {
            throw new IllegalArgumentException("version, tick and sequence must be non-negative");
        }
        Objects.requireNonNull(timestamp, "timestamp");
        Objects.requireNonNull(result, "result");
        Objects.requireNonNull(position, "position");
        observed = Map.copyOf(Objects.requireNonNull(observed, "observed"));
        legalEnvelope = Map.copyOf(Objects.requireNonNull(legalEnvelope, "legalEnvelope"));
        if (!Double.isFinite(residual) || residual < 0.0D
                || !Double.isFinite(uncertainty) || uncertainty < 0.0D || uncertainty > 1.0D
                || qualitativePingMillis < -1 || !Double.isFinite(jitterMillis) || jitterMillis < 0.0D
                || !Double.isFinite(tickDurationMillis) || tickDurationMillis < 0.0D) {
            throw new IllegalArgumentException("invalid evidence metrics");
        }
        uncertaintyReasons = List.copyOf(Objects.requireNonNull(uncertaintyReasons, "uncertaintyReasons"));
        trustedActions = List.copyOf(Objects.requireNonNull(trustedActions, "trustedActions"));
        requireText(annihilationClass, "annihilationClass", 96);
        requireText(matchPhase, "matchPhase", 96);
        requireText(explanation, "explanation", 512);
    }

    private static void requireText(String value, String name, int maximum) {
        Objects.requireNonNull(value, name);
        if (value.isBlank() || value.length() > maximum) {
            throw new IllegalArgumentException(name + " must contain 1-" + maximum + " characters");
        }
    }
}
