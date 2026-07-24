package dev.annihilation.anticheat.checks.combat;

import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;

public record ReachContext(CombatSnapshot attacker, List<CombatSnapshot> victimCandidates,
                           double maximumRange, OptionalDouble blockOcclusionDistance,
                           double latencyUncertainty, double tickUncertainty,
                           List<String> relevantModifiers, boolean unresolvedModifiers) {
    public ReachContext {
        Objects.requireNonNull(attacker, "attacker");
        victimCandidates = List.copyOf(Objects.requireNonNull(victimCandidates, "victimCandidates"));
        Objects.requireNonNull(blockOcclusionDistance, "blockOcclusionDistance");
        relevantModifiers = List.copyOf(Objects.requireNonNull(relevantModifiers, "relevantModifiers"));
        if (!Double.isFinite(maximumRange) || maximumRange <= 0.0D || maximumRange > 16.0D
                || !unit(latencyUncertainty) || !unit(tickUncertainty)
                || blockOcclusionDistance.isPresent() && (!Double.isFinite(blockOcclusionDistance.orElseThrow())
                || blockOcclusionDistance.orElseThrow() < 0.0D)) {
            throw new IllegalArgumentException("invalid reach context");
        }
    }

    private static boolean unit(double value) {
        return Double.isFinite(value) && value >= 0.0D && value <= 1.0D;
    }
}
