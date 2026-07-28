package dev.annihilation.anticheat.checks.mining;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.EvidenceRecord;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.observation.DigObservation;
import dev.annihilation.anticheat.common.observation.HeldItemObservation;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import dev.annihilation.anticheat.checks.CheckEvaluation;
import dev.annihilation.anticheat.checks.CheckEvidenceFactory;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Ordered client digging state. Timing is measured in server game ticks, never packet wall time.
 * The one-tick completion tolerance represents start-tick accounting, not a configurable buffer.
 */
public final class MiningStateMachine {
    public static final String CHECK_ID = "mining_sequence_1_21_11";
    public static final int CHECK_VERSION = 1;
    private static final int START_TICK_ACCOUNTING_TOLERANCE = 1;
    private static final double RANGE_NUMERICAL_TOLERANCE = 0.03D;
    private final Map<PlayerKey, Attempt> attempts = new HashMap<>();

    public CheckEvaluation evaluate(DigObservation dig, PlayerStateSnapshot state, MiningContext context,
                                    Instant timestamp, PlayerContextSnapshot playerContext) {
        Objects.requireNonNull(dig, "dig");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(context, "context");
        return switch (dig.action()) {
            case START -> start(dig, state, context);
            case ABORT -> abort(dig);
            case FINISH -> finish(dig, state, context, timestamp, playerContext);
        };
    }

    public void observeToolChange(HeldItemObservation observation) {
        Attempt attempt = attempts.get(observation.player());
        if (attempt != null && observation.sequence() > attempt.startSequence) attempt.toolChanged = true;
    }

    public void clear(PlayerKey player) {
        attempts.remove(Objects.requireNonNull(player, "player"));
    }

    private CheckEvaluation start(DigObservation dig, PlayerStateSnapshot state, MiningContext context) {
        if (!stable(state, context)) {
            attempts.remove(dig.player());
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        Attempt previous = attempts.put(dig.player(), new Attempt(target(dig), dig.serverTick(), dig.sequence(), context));
        if (previous != null && !previous.target.equals(target(dig))) {
            // Vanilla sequencing around target changes varies; preserve ordering but do not accuse.
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        return CheckEvaluation.withoutEvidence(context.creative() || context.authorizedInstantBreak()
                ? CheckResult.EXEMPT : CheckResult.VALID);
    }

    private CheckEvaluation abort(DigObservation dig) {
        Attempt attempt = attempts.get(dig.player());
        if (attempt != null && attempt.target.equals(target(dig))) {
            attempts.remove(dig.player());
            return CheckEvaluation.withoutEvidence(CheckResult.VALID);
        }
        return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
    }

    private CheckEvaluation finish(DigObservation dig, PlayerStateSnapshot state, MiningContext finish,
                                   Instant timestamp, PlayerContextSnapshot playerContext) {
        Attempt attempt = attempts.remove(dig.player());
        if (!stable(state, finish)) return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        if (finish.creative() || finish.authorizedInstantBreak()) {
            return CheckEvaluation.withoutEvidence(CheckResult.EXEMPT);
        }
        if (attempt == null) {
            return evidence(dig, state, finish, timestamp, playerContext, 1.0D,
                    Map.of("startPacketPresent", 0.0D), Map.of("requiredStartPacket", 1.0D),
                    "Finish-dig arrived without a valid ordered start-dig packet in the current stable session");
        }
        if (!attempt.target.equals(target(dig))) {
            return evidence(dig, state, finish, timestamp, playerContext, 1.0D,
                    Map.of("finishX", (double) dig.x(), "finishY", (double) dig.y(), "finishZ", (double) dig.z()),
                    Map.of("startX", (double) attempt.target.x, "startY", (double) attempt.target.y,
                            "startZ", (double) attempt.target.z),
                    "Finish-dig target did not match the active ordered mining target");
        }
        if (attempt.toolChanged || !attempt.context.toolFingerprint().equals(finish.toolFingerprint())) {
            // Inventory timing is not fully reconstructed yet. A tool change is ambiguity, not proof.
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        if (finish.resourceRegenerationExpected()
                || !"AIR".equals(finish.material())
                && !attempt.context.blockFingerprint().equals(finish.blockFingerprint())) {
            return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        }
        if (finish.distanceToBlock() > finish.maximumInteractionRange() + RANGE_NUMERICAL_TOLERANCE) {
            return evidence(dig, state, finish, timestamp, playerContext,
                    finish.distanceToBlock() - finish.maximumInteractionRange(),
                    Map.of("distanceToBlock", finish.distanceToBlock()),
                    Map.of("maximumBlockInteractionRange", finish.maximumInteractionRange(),
                            "numericalTolerance", RANGE_NUMERICAL_TOLERANCE),
                    "Finish-dig target remained outside the allowed block interaction range");
        }
        if (finish.occlusionKnown() && finish.occluded()) {
            return evidence(dig, state, finish, timestamp, playerContext, 1.0D,
                    Map.of("confirmedOcclusion", 1.0D), Map.of("allowedOcclusion", 0.0D),
                    "Finish-dig target was behind a confirmed solid-block occlusion");
        }
        double progress = Math.max(attempt.context.breakProgressPerTick(), finish.breakProgressPerTick());
        if (!(progress > 0.0D)) return CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
        int requiredTicks = Math.max(1, (int) Math.ceil((1.0D / progress) - 1.0E-12D));
        int earliestElapsed = Math.max(0, requiredTicks - START_TICK_ACCOUNTING_TOLERANCE);
        long elapsed = Math.max(0L, dig.serverTick() - attempt.startTick);
        if (elapsed < earliestElapsed) {
            double early = earliestElapsed - elapsed;
            return evidence(dig, state, finish, timestamp, playerContext, early,
                    Map.of("elapsedServerTicks", (double) elapsed, "breakProgressPerTick", progress),
                    Map.of("earliestLegalElapsedTicks", (double) earliestElapsed,
                            "startTickAccountingTolerance", (double) START_TICK_ACCOUNTING_TOLERANCE),
                    attempt.context.material() + " finish-dig arrived " + (long) early
                            + " tick(s) before the earliest legal completion after Paper break speed, tool, effects, ground state, attributes, and registered class modifiers were applied");
        }
        return CheckEvaluation.withoutEvidence(CheckResult.VALID);
    }

    private static boolean stable(PlayerStateSnapshot state, MiningContext context) {
        return context.available() && state.current().isPresent() && !state.transition()
                && !state.tickHealth().degraded() && state.uncertainty().score() < 0.45D
                && state.pendingTeleports().isEmpty();
    }

    private static CheckEvaluation evidence(DigObservation dig, PlayerStateSnapshot state,
                                            MiningContext context, Instant timestamp,
                                            PlayerContextSnapshot playerContext, double residual,
                                            Map<String, Double> observed, Map<String, Double> legal,
                                            String explanation) {
        List<String> modifiers = context.relevantModifiers();
        EvidenceRecord record = CheckEvidenceFactory.create(state, CHECK_ID, CHECK_VERSION,
                CheckResult.SUSPICIOUS, timestamp, residual, observed, legal, playerContext,
                modifiers, explanation);
        return new CheckEvaluation(CheckResult.SUSPICIOUS, java.util.Optional.of(record));
    }

    private static Target target(DigObservation dig) {
        return new Target(dig.world().value(), dig.x(), dig.y(), dig.z());
    }

    private record Target(String world, int x, int y, int z) { }

    private static final class Attempt {
        private final Target target;
        private final long startTick;
        private final long startSequence;
        private final MiningContext context;
        private boolean toolChanged;

        private Attempt(Target target, long startTick, long startSequence, MiningContext context) {
            this.target = target;
            this.startTick = startTick;
            this.startSequence = startSequence;
            this.context = context;
        }
    }
}
