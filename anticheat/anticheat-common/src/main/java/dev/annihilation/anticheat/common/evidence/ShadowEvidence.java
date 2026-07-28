package dev.annihilation.anticheat.common.evidence;

import java.util.Objects;

public record ShadowEvidence(EvidenceId id, ReplayId replayId, EvidenceRecord finding,
                             CheckMaturity maturity, EvidenceFamily family,
                             EvidenceSeverity severity, double confidence, double violationLevel,
                             double evidenceScore, long evidenceCount, PlayerContextSnapshot context,
                             String velocityState, String teleportState, String engineName,
                             String engineVersion, String rawVerbose) {
    public ShadowEvidence {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(replayId, "replayId");
        Objects.requireNonNull(finding, "finding");
        Objects.requireNonNull(maturity, "maturity");
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(context, "context");
        if (!Double.isFinite(confidence) || confidence < 0.0D || confidence > 1.0D
                || !Double.isFinite(violationLevel) || violationLevel < 0.0D
                || !Double.isFinite(evidenceScore) || evidenceScore < 0.0D || evidenceCount <= 0L) {
            throw new IllegalArgumentException("invalid accumulated evidence values");
        }
        velocityState = state(velocityState, "velocityState");
        teleportState = state(teleportState, "teleportState");
        engineName = state(engineName, "engineName");
        engineVersion = state(engineVersion, "engineVersion");
        rawVerbose = bounded(rawVerbose, "rawVerbose", 1_024);
    }

    private static String state(String value, String name) {
        return bounded(value, name, 160);
    }

    private static String bounded(String value, String name, int maximum) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty() || checked.length() > maximum) {
            throw new IllegalArgumentException(name + " must contain 1-" + maximum + " characters");
        }
        return checked;
    }
}
