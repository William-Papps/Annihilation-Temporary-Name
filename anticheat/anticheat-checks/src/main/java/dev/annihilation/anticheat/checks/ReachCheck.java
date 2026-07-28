package dev.annihilation.anticheat.checks;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.EvidenceRecord;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.observation.AttackObservation;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import dev.annihilation.anticheat.checks.combat.AxisAlignedBox;
import dev.annihilation.anticheat.checks.combat.CombatSnapshot;
import dev.annihilation.anticheat.checks.combat.ReachContext;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;

public final class ReachCheck {
    public static final String CHECK_ID = "reach_historical_ray_1_21_11";
    public static final int CHECK_VERSION = 2;
    private static final double NUMERICAL_TOLERANCE = 0.03D;

    public CheckEvaluation evaluate(AttackObservation attack, PlayerStateSnapshot state,
                                    ReachContext context, Instant timestamp,
                                    PlayerContextSnapshot playerContext) {
        Objects.requireNonNull(attack, "attack");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(context, "context");
        if (state.transition() || state.tickHealth().degraded() || state.uncertainty().score() >= 0.45D
                || context.attacker().teleportPending() || context.attacker().velocityPending()
                || !context.attacker().valid() || context.victimCandidates().isEmpty()
                || context.unresolvedModifiers()) {
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        MotionVector look = look(context.attacker().position().yaw(), context.attacker().position().pitch());
        double eyeX = context.attacker().position().x();
        double eyeY = context.attacker().position().y() + context.attacker().eyeHeight();
        double eyeZ = context.attacker().position().z();
        List<Double> intersections = new ArrayList<>();
        List<Double> closestDistances = new ArrayList<>();
        int occluded = 0;
        boolean missedLegalCandidate = false;
        for (CombatSnapshot victim : context.victimCandidates()) {
            if (!victim.valid() || victim.teleportPending() || victim.velocityPending()
                    || !victim.position().world().equals(context.attacker().position().world())) {
                return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
            }
            double closestDistance = distanceToBox(eyeX, eyeY, eyeZ, victim.boundingBox());
            closestDistances.add(closestDistance);
            OptionalDouble distance = intersect(eyeX, eyeY, eyeZ, look, victim.boundingBox());
            if (distance.isEmpty()) {
                missedLegalCandidate |= closestDistance <= context.maximumRange() + NUMERICAL_TOLERANCE;
                continue;
            }
            double value = distance.orElseThrow();
            intersections.add(value);
            boolean blocked = context.blockOcclusionDistance().isPresent()
                    && context.blockOcclusionDistance().orElseThrow() + NUMERICAL_TOLERANCE < value;
            if (blocked) occluded++;
            if (!blocked && value <= context.maximumRange() + NUMERICAL_TOLERANCE) {
                return CheckEvaluation.withoutEvidence(CheckResult.VALID);
            }
        }
        double minimumClosest = closestDistances.stream().mapToDouble(Double::doubleValue).min().orElseThrow();
        double maximumClosest = closestDistances.stream().mapToDouble(Double::doubleValue).max().orElseThrow();
        // Rotation can be stale at the attack boundary. A ray miss remains inconclusive whenever
        // any historical target box was geometrically close enough for an otherwise legal hit.
        // If every box is beyond the interaction range, however, no possible look direction can
        // make the attack legal and the eye-to-box lower bound is deterministic reach evidence.
        if (missedLegalCandidate) {
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        double minimum = intersections.isEmpty() ? minimumClosest
                : intersections.stream().mapToDouble(Double::doubleValue).min().orElseThrow();
        double maximum = intersections.isEmpty() ? maximumClosest
                : intersections.stream().mapToDouble(Double::doubleValue).max().orElseThrow();
        long minimumVictimTick = context.victimCandidates().stream().mapToLong(CombatSnapshot::serverTick)
                .min().orElseThrow();
        long maximumVictimTick = context.victimCandidates().stream().mapToLong(CombatSnapshot::serverTick)
                .max().orElseThrow();
        boolean allOccluded = !intersections.isEmpty() && occluded == intersections.size();
        double residual = allOccluded ? Math.max(NUMERICAL_TOLERANCE, minimum)
                : Math.max(0.0D, minimum - context.maximumRange());
        String explanation = allOccluded
                ? "Attack ray intersected every plausible victim reconstruction only behind a confirmed current solid-block occlusion"
                : intersections.isEmpty()
                ? "Every plausible historical victim box remained beyond the allowed entity interaction range even at its closest point to the attacker eye; minimum="
                + minimumClosest + " across " + closestDistances.size() + " historical candidate(s); look ray was unavailable for a stronger intersection measurement"
                : "Attack ray could not intersect any plausible victim reconstruction within the allowed entity interaction range; minimum="
                + minimum + " across " + intersections.size() + " historical candidate(s)";
        EvidenceRecord evidence = CheckEvidenceFactory.create(state, CHECK_ID, CHECK_VERSION,
                CheckResult.SUSPICIOUS, timestamp, residual,
                Map.ofEntries(
                        Map.entry("minimumEvaluatedDistance", minimum),
                        Map.entry("maximumEvaluatedDistance", maximum),
                        Map.entry("minimumRayIntersection", intersections.isEmpty() ? -1.0D : minimum),
                        Map.entry("maximumRayIntersection", intersections.isEmpty() ? -1.0D : maximum),
                        Map.entry("historicalCandidates", (double) context.victimCandidates().size()),
                        Map.entry("rayIntersections", (double) intersections.size()),
                        Map.entry("occludedIntersections", (double) occluded),
                        Map.entry("minimumEyeToBoxDistance", minimumClosest),
                        Map.entry("maximumEyeToBoxDistance", maximumClosest),
                        Map.entry("attackPacketSequence", (double) attack.sequence()),
                        Map.entry("attackerEyeX", eyeX),
                        Map.entry("attackerEyeY", eyeY),
                        Map.entry("attackerEyeZ", eyeZ)),
                Map.of("maximumEntityInteractionRange", context.maximumRange(),
                        "numericalTolerance", NUMERICAL_TOLERANCE,
                        "lookX", look.x(), "lookY", look.y(), "lookZ", look.z(),
                        "victimSnapshotMinimumTick", (double) minimumVictimTick,
                        "victimSnapshotMaximumTick", (double) maximumVictimTick,
                        "latencyUncertainty", context.latencyUncertainty(),
                        "tickUncertainty", context.tickUncertainty()), playerContext,
                context.relevantModifiers(), explanation);
        return new CheckEvaluation(CheckResult.SUSPICIOUS, java.util.Optional.of(evidence));
    }

    static MotionVector look(float yaw, float pitch) {
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(pitch);
        double cosine = Math.cos(pitchRadians);
        return new MotionVector(-Math.sin(yawRadians) * cosine, -Math.sin(pitchRadians),
                Math.cos(yawRadians) * cosine);
    }

    static OptionalDouble intersect(double originX, double originY, double originZ,
                                    MotionVector direction, AxisAlignedBox box) {
        double minimum = 0.0D;
        double maximum = Double.POSITIVE_INFINITY;
        double[] origins = {originX, originY, originZ};
        double[] directions = {direction.x(), direction.y(), direction.z()};
        double[] minima = {box.minX(), box.minY(), box.minZ()};
        double[] maxima = {box.maxX(), box.maxY(), box.maxZ()};
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(directions[axis]) < 1.0E-12D) {
                if (origins[axis] < minima[axis] || origins[axis] > maxima[axis]) return OptionalDouble.empty();
                continue;
            }
            double first = (minima[axis] - origins[axis]) / directions[axis];
            double second = (maxima[axis] - origins[axis]) / directions[axis];
            if (first > second) {
                double swap = first;
                first = second;
                second = swap;
            }
            minimum = Math.max(minimum, first);
            maximum = Math.min(maximum, second);
            if (maximum < minimum) return OptionalDouble.empty();
        }
        return maximum < 0.0D ? OptionalDouble.empty() : OptionalDouble.of(Math.max(0.0D, minimum));
    }

    static double distanceToBox(double x, double y, double z, AxisAlignedBox box) {
        double dx = axisDistance(x, box.minX(), box.maxX());
        double dy = axisDistance(y, box.minY(), box.maxY());
        double dz = axisDistance(z, box.minZ(), box.maxZ());
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static double axisDistance(double value, double minimum, double maximum) {
        if (value < minimum) return minimum - value;
        if (value > maximum) return value - maximum;
        return 0.0D;
    }
}
