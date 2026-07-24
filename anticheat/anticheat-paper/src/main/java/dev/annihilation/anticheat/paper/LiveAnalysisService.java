package dev.annihilation.anticheat.paper;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.PlayerRisk;
import dev.annihilation.anticheat.checks.CheckEvaluation;
import dev.annihilation.anticheat.checks.ImpossiblePacketCheck;
import dev.annihilation.anticheat.checks.InvalidGroundCheck;
import dev.annihilation.anticheat.checks.MovementPredictionCheck;
import dev.annihilation.anticheat.checks.ReachCheck;
import dev.annihilation.anticheat.checks.mining.MiningStateMachine;
import dev.annihilation.anticheat.checks.TimerCheck;
import dev.annihilation.anticheat.checks.VelocityResponseCheck;
import dev.annihilation.anticheat.common.alert.AlertAggregator;
import dev.annihilation.anticheat.common.alert.AlertEvent;
import dev.annihilation.anticheat.common.alert.AlertPolicy;
import dev.annihilation.anticheat.common.alert.BoundedAlertOutbox;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.BoundedEvidenceRepository;
import dev.annihilation.anticheat.common.evidence.CheckMaturity;
import dev.annihilation.anticheat.common.evidence.EvidenceAccumulator;
import dev.annihilation.anticheat.common.evidence.EvidenceFamily;
import dev.annihilation.anticheat.common.evidence.EvidencePolicy;
import dev.annihilation.anticheat.common.evidence.FamilyEvidenceProfile;
import dev.annihilation.anticheat.common.evidence.FamilyEvidenceProfileRepository;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.evidence.ReplayId;
import dev.annihilation.anticheat.common.evidence.ShadowEvidence;
import dev.annihilation.anticheat.common.integration.DefaultAnticheatIntegration;
import dev.annihilation.anticheat.common.metrics.ProcessingMetrics;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import dev.annihilation.anticheat.common.observation.AttackObservation;
import dev.annihilation.anticheat.common.observation.DigObservation;
import dev.annihilation.anticheat.common.observation.HeldItemObservation;
import dev.annihilation.anticheat.common.observation.PacketAnomalyObservation;
import dev.annihilation.anticheat.common.observation.VelocityObservation;
import dev.annihilation.anticheat.common.state.StateTransition;
import dev.annihilation.anticheat.paper.config.AnticheatConfiguration;
import dev.annihilation.anticheat.simulation.MovementEnvironment;
import dev.annihilation.anticheat.simulation.Physics_1_21_11;
import dev.annihilation.anticheat.simulation.collision.CollisionAvailability;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.bukkit.GameMode;
import org.bukkit.entity.Pose;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

/** Connects deterministic checks to ordered packet state. This class has no gameplay mutation paths. */
final class LiveAnalysisService {
    private final Supplier<AnticheatConfiguration> configuration;
    private final DefaultAnticheatIntegration integration;
    private final BoundedEvidenceRepository evidenceRepository;
    private final BoundedAlertOutbox outbox;
    private final StaffAlertService staffAlerts;
    private final ShadowStorageService storage;
    private final CalibrationService calibration;
    private final CombatHistoryService combatHistory;
    private final PaperMiningObservationCache miningObservationCache;
    private final ReplayCaptureService replays = new ReplayCaptureService();
    private final MovementPredictionCheck movement = new MovementPredictionCheck(new Physics_1_21_11());
    private final TimerCheck timer = new TimerCheck();
    private final VelocityResponseCheck velocity = new VelocityResponseCheck();
    private final InvalidGroundCheck invalidGround = new InvalidGroundCheck();
    private final ImpossiblePacketCheck impossible = new ImpossiblePacketCheck();
    private final ReachCheck reach = new ReachCheck();
    private final MiningStateMachine mining = new MiningStateMachine();
    private final ProcessingMetrics movementMetrics = new ProcessingMetrics();
    private final ProcessingMetrics collisionMetrics = new ProcessingMetrics();
    private final ProcessingMetrics reachMetrics = new ProcessingMetrics();
    private final ProcessingMetrics miningMetrics = new ProcessingMetrics();
    private final ProcessingMetrics combatHistoryMetrics = new ProcessingMetrics();
    private final ProcessingMetrics evidenceMetrics = new ProcessingMetrics();
    private final ProcessingMetrics alertMetrics = new ProcessingMetrics();
    private AnticheatConfiguration policyConfiguration;
    private EvidenceAccumulator accumulator;
    private FamilyEvidenceProfileRepository familyProfiles;
    private AlertAggregator aggregator;
    private final java.util.Map<String, PlayerKey> playersByName = new java.util.HashMap<>();
    private final java.util.Map<PlayerKey, String> namesByPlayer = new java.util.HashMap<>();

    LiveAnalysisService(Supplier<AnticheatConfiguration> configuration, DefaultAnticheatIntegration integration,
                        BoundedEvidenceRepository evidenceRepository, BoundedAlertOutbox outbox,
                        StaffAlertService staffAlerts, ShadowStorageService storage,
                        CalibrationService calibration, CombatHistoryService combatHistory,
                        PaperMiningObservationCache miningObservationCache) {
        this.configuration = configuration;
        this.integration = integration;
        this.evidenceRepository = evidenceRepository;
        this.outbox = outbox;
        this.staffAlerts = staffAlerts;
        this.storage = storage;
        this.calibration = calibration;
        this.combatHistory = combatHistory;
        this.miningObservationCache = miningObservationCache;
        refreshPolicies();
    }

    void accept(StateTransition transition, Player player) {
        refreshPolicies();
        replays.record(transition);
        AnticheatConfiguration.CheckSettings enabled = configuration.get().checks();
        PlayerContextSnapshot context = integration.context(transition.after().player(), player.getName());
        playersByName.put(player.getName().toLowerCase(Locale.ROOT), transition.after().player());
        namesByPlayer.put(transition.after().player(), player.getName().toLowerCase(Locale.ROOT));
        List<dev.annihilation.anticheat.api.ActiveTrustedAction> activeActionViews =
                integration.activeActionViews(transition.after().player());
        List<dev.annihilation.anticheat.api.TrustedServerAction> activeActions = activeActionViews.stream()
                .map(dev.annihilation.anticheat.api.ActiveTrustedAction::action).toList();
        List<String> trustedActions = activeActionViews.stream()
                .map(view -> view.action().source().plugin() + ":" + view.action().source().mechanic()
                        + ":id=" + view.id() + ":ticks=" + view.startTick() + "-" + view.expiryTick())
                .toList();
        MovementActionResolution movementActions = movementActions(activeActions);
        List<PendingEvaluation> evaluations = new ArrayList<>(6);
        Instant now = Instant.now();

        if (transition.observation() instanceof PacketAnomalyObservation anomaly && enabled.impossiblePackets()) {
            evaluations.add(new PendingEvaluation(ImpossiblePacketCheck.CHECK_ID, EvidenceFamily.PACKET,
                    impossible.evaluate(anomaly, transition.after(), now, context)));
        }
        if (transition.observation() instanceof VelocityObservation observation) {
            velocity.observe(observation, transition.after());
        }
        if (transition.observation() instanceof AttackObservation attack && enabled.reach()) {
            long stageStart = System.nanoTime();
            CombatActionResolution combat = combatActions(activeActions);
            CheckEvaluation reachResult = combatHistory.context(attack, player, transition.after(),
                            combat.descriptions(), combat.maximumRange(), combat.unresolved())
                    .map(reachContext -> reach.evaluate(attack, transition.after(), reachContext, now, context))
                    .orElseGet(() -> CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE));
            evaluations.add(new PendingEvaluation(ReachCheck.CHECK_ID, EvidenceFamily.COMBAT, reachResult));
            calibration.captureDiagnostic(player, "combat", reachResult,
                    "attackSequence=" + attack.sequence() + " targetEntity=" + attack.targetEntityId()
                            + " historicalContext=" + combatHistory.lastContextSummary());
            reachMetrics.record(System.nanoTime() - stageStart);
        }
        if (transition.observation() instanceof HeldItemObservation toolChange) {
            mining.observeToolChange(toolChange);
        }
        if (transition.observation() instanceof DigObservation dig && enabled.mining()) {
            long stageStart = System.nanoTime();
            boolean clientOnGround = transition.after().current().map(value -> value.onGround()).orElse(false);
            var miningContext = dig.action() == DigObservation.Action.START
                    ? miningObservationCache.consume(dig).orElseGet(() ->
                    PaperMiningContext.capture(player, dig, activeActions, clientOnGround))
                    : PaperMiningContext.capture(player, dig, activeActions, clientOnGround);
            CheckEvaluation miningResult = mining.evaluate(dig, transition.after(), miningContext, now, context);
            evaluations.add(new PendingEvaluation(MiningStateMachine.CHECK_ID, EvidenceFamily.MINING, miningResult));
            calibration.captureDiagnostic(player, "mining", miningResult,
                    "action=" + dig.action() + " sequence=" + dig.sequence() + " block="
                            + dig.x() + "," + dig.y() + "," + dig.z() + " material="
                            + miningContext.material() + " progressPerTick="
                            + miningContext.breakProgressPerTick() + " tool=" + miningContext.toolFingerprint()
                            + " modifiers=" + miningContext.relevantModifiers());
            miningMetrics.record(System.nanoTime() - stageStart);
        }
        if (transition.observation() instanceof MovementObservation observation) {
            long movementStart = System.nanoTime();
            long collisionStart = System.nanoTime();
            boolean capturingCalibration = calibration.isCapturing(transition.after().player());
            PaperCollisionSnapshot collision = transition.after().current()
                    .map(current -> PaperCollisionSnapshot.capture(player.getWorld(), current.position(),
                            transition.after().tickHealth().tick(), capturingCalibration))
                    .orElse(null);
            collisionMetrics.record(System.nanoTime() - collisionStart);
            if (enabled.timer()) evaluations.add(new PendingEvaluation(TimerCheck.CHECK_ID, EvidenceFamily.MOVEMENT,
                    timer.evaluate(observation, transition.after(), now, context)));
            if (collision != null) {
                MovementEnvironment environment = environment(player, collision, transition);
                CheckEvaluation prediction = CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE);
                if (enabled.movementPrediction() && transition.after().pendingVelocities().isEmpty()) {
                    prediction = movementActions.unresolved()
                            ? CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE)
                            : movement.evaluateLive(observation, transition.after(), environment, now,
                            movementActions.descriptions(), context.annihilationClass(), context.phase());
                    evaluations.add(new PendingEvaluation(MovementPredictionCheck.CHECK_ID,
                            EvidenceFamily.MOVEMENT, prediction));
                }
                if (enabled.invalidGround()) evaluations.add(new PendingEvaluation(
                        InvalidGroundCheck.CHECK_ID, EvidenceFamily.MOVEMENT, movementActions.collisionUnresolved()
                        ? CheckEvaluation.withoutEvidence(CheckResult.INCONCLUSIVE)
                        : invalidGround.evaluate(observation, transition.after(), collision, now, context)));
                if (enabled.velocity()) evaluations.add(new PendingEvaluation(
                        VelocityResponseCheck.CHECK_ID, EvidenceFamily.MOVEMENT,
                        velocity.evaluate(observation, transition.after(), now, context,
                                collision.availability() == CollisionAvailability.AVAILABLE)));
                if (capturingCalibration) {
                    calibration.captureMovement(player, observation, transition, collision, environment,
                            prediction, context, trustedActions);
                }
            }
            movementMetrics.record(System.nanoTime() - movementStart);
        }
        for (PendingEvaluation pending : evaluations) {
            CheckEvaluation evaluation = pending.evaluation();
            double residual = evaluation.evidence().map(value -> value.residual()).orElse(0.0D);
            double uncertainty = evaluation.evidence().map(value -> value.uncertainty())
                    .orElse(transition.after().uncertainty().score());
            familyProfiles.observe(transition.after().player(), pending.family(), pending.checkId(),
                    evaluation.result(), now, residual, uncertainty);
            record(evaluation, context, transition);
        }
    }

    void tick() {
        refreshPolicies();
        aggregator.flushDue(Instant.now()).forEach(this::publish);
    }

    void clear(PlayerKey player) {
        movement.clear(player);
        timer.clear(player);
        velocity.clear(player);
        mining.clear(player);
        miningObservationCache.clear(player);
        replays.clear(player);
        integration.clear(player);
        familyProfiles.clear(player);
        String name = namesByPlayer.remove(player);
        if (name != null) playersByName.remove(name, player);
    }

    BoundedEvidenceRepository repository() { return evidenceRepository; }
    ShadowStorageService storage() { return storage; }
    BoundedAlertOutbox outbox() { return outbox; }
    CalibrationService calibration() { return calibration; }

    void recordCombatHistoryCost(long nanos) { combatHistoryMetrics.record(nanos); }

    PerformanceSnapshot performance() {
        return new PerformanceSnapshot(movementMetrics.snapshot(), collisionMetrics.snapshot(),
                reachMetrics.snapshot(), miningMetrics.snapshot(), combatHistoryMetrics.snapshot(),
                evidenceMetrics.snapshot(), alertMetrics.snapshot());
    }

    List<FamilyEvidenceProfile> familyProfiles(String playerName) {
        PlayerKey player = playersByName.get(playerName.toLowerCase(Locale.ROOT));
        return player == null ? List.of() : familyProfiles.profiles(player, Instant.now());
    }

    private static CombatActionResolution combatActions(
            List<dev.annihilation.anticheat.api.TrustedServerAction> actions) {
        List<String> descriptions = new ArrayList<>();
        double maximumRange = 0.0D;
        boolean unresolved = false;
        for (var action : actions) {
            if (action instanceof dev.annihilation.anticheat.api.CombatModifierRequest modifier) {
                descriptions.add(action.source().plugin() + ":" + action.source().mechanic()
                        + ":" + modifier.type());
                if (modifier.type() == dev.annihilation.anticheat.api.CombatModifierType.ATTACK_RANGE) {
                    maximumRange = Math.max(maximumRange, modifier.maximumRange());
                } else {
                    unresolved = true;
                }
            } else if (action instanceof dev.annihilation.anticheat.api.AbilityWindowRequest window
                    && window.domains().contains(dev.annihilation.anticheat.api.AbilityDomain.COMBAT)) {
                descriptions.add(action.source().plugin() + ":" + action.source().mechanic()
                        + ":domain-only");
                unresolved = true;
            }
        }
        return new CombatActionResolution(List.copyOf(descriptions), maximumRange, unresolved);
    }

    private record CombatActionResolution(List<String> descriptions, double maximumRange,
                                          boolean unresolved) { }

    private static MovementActionResolution movementActions(
            List<dev.annihilation.anticheat.api.TrustedServerAction> actions) {
        List<String> descriptions = new ArrayList<>();
        boolean unresolved = false;
        boolean collisionUnresolved = false;
        for (var action : actions) {
            boolean relevant = action instanceof dev.annihilation.anticheat.api.TeleportRequest
                    || action instanceof dev.annihilation.anticheat.api.VelocityRequest
                    || action instanceof dev.annihilation.anticheat.api.MovementModifierRequest;
            if (action instanceof dev.annihilation.anticheat.api.CollisionModifierRequest) {
                relevant = true;
                collisionUnresolved = true;
            } else if (action instanceof dev.annihilation.anticheat.api.AbilityWindowRequest window
                    && (window.domains().contains(dev.annihilation.anticheat.api.AbilityDomain.MOVEMENT_PREDICTION)
                    || window.domains().contains(dev.annihilation.anticheat.api.AbilityDomain.COLLISION))) {
                relevant = true;
                collisionUnresolved |= window.domains().contains(
                        dev.annihilation.anticheat.api.AbilityDomain.COLLISION);
            }
            if (relevant) {
                descriptions.add(action.source().plugin() + ":" + action.source().mechanic()
                        + ":" + action.getClass().getSimpleName());
                // Versioned action application is not complete; only this exact active window is ambiguous.
                unresolved = true;
            }
        }
        return new MovementActionResolution(List.copyOf(descriptions), unresolved, collisionUnresolved);
    }

    private record MovementActionResolution(List<String> descriptions, boolean unresolved,
                                            boolean collisionUnresolved) { }

    private void record(CheckEvaluation evaluation, PlayerContextSnapshot context, StateTransition transition) {
        long stageStart = System.nanoTime();
        if ((evaluation.result() != CheckResult.SUSPICIOUS && evaluation.result() != CheckResult.INVALID)
                || evaluation.evidence().isEmpty()) {
            evidenceMetrics.record(System.nanoTime() - stageStart);
            return;
        }
        ReplayId replayId = replayId();
        String velocityState = transition.after().pendingVelocities().isEmpty() ? "none"
                : transition.after().pendingVelocities().size() + " pending server velocity record(s)";
        String teleportState = transition.after().pendingTeleports().isEmpty() ? "none"
                : transition.after().pendingTeleports().size() + " pending server teleport record(s)";
        String checkId = evaluation.evidence().orElseThrow().checkId();
        ShadowEvidence evidence = accumulator.accumulate(evaluation.evidence().orElseThrow(), context, replayId,
                maturity(checkId), family(checkId), velocityState, teleportState);
        evidenceRepository.add(evidence);
        storage.store(evidence, configuration.get().replayRecording()
                ? replays.snapshot(evidence.finding().player()) : Optional.empty());
        integration.publishRisk(evidence.finding().player(), new PlayerRisk(evidence.confidence(),
                (int) Math.min(Integer.MAX_VALUE, evidence.evidenceCount()),
                evidence.finding().tickDurationMillis() > 60.0D, List.of(evidence.finding().checkId())));
        var config = configuration.get();
        if (evidence.maturity().permitsOrdinaryAlerts() || config.alerts().includeExperimental()
                || config.discord().includeExperimental()) {
            aggregator.accept(evidence, evidence.finding().timestamp()).ifPresent(this::publish);
        }
        evidenceMetrics.record(System.nanoTime() - stageStart);
    }

    private void publish(AlertEvent event) {
        long stageStart = System.nanoTime();
        var config = configuration.get();
        if (event.evidence().maturity().permitsOrdinaryAlerts() || config.alerts().includeExperimental()) {
            staffAlerts.publish(event);
        }
        var discord = config.discord();
        if (discord.enabled() && discord.anticheatEnabled()
                && (event.evidence().maturity().permitsOrdinaryAlerts() || discord.includeExperimental())
                && event.evidence().severity().isAtLeast(discord.minimumSeverity())) outbox.publish(event);
        alertMetrics.record(System.nanoTime() - stageStart);
    }

    private static CheckMaturity maturity(String checkId) {
        // No live check has passed the legitimacy/cheat trace completion gates in this correction milestone yet.
        return CheckMaturity.EXPERIMENTAL;
    }

    private static EvidenceFamily family(String checkId) {
        if (checkId.startsWith("impossible_packet")) return EvidenceFamily.PACKET;
        if (checkId.startsWith("reach") || checkId.startsWith("combat")) return EvidenceFamily.COMBAT;
        if (checkId.startsWith("mining") || checkId.startsWith("fast_mining")) return EvidenceFamily.MINING;
        return EvidenceFamily.MOVEMENT;
    }

    private void refreshPolicies() {
        AnticheatConfiguration current = configuration.get();
        if (current == policyConfiguration) return;
        var evidence = current.evidence();
        accumulator = new EvidenceAccumulator(new EvidencePolicy(evidence.halfLife(), evidence.mediumScore(),
                evidence.highScore(), evidence.criticalScore()));
        if (familyProfiles == null) {
            familyProfiles = new FamilyEvidenceProfileRepository(new EvidencePolicy(evidence.halfLife(),
                    evidence.mediumScore(), evidence.highScore(), evidence.criticalScore()));
        }
        var alert = current.alerts();
        aggregator = new AlertAggregator(new AlertPolicy(alert.minimumSeverity(), alert.duplicateWindow(),
                alert.playerCooldown(), alert.checkCooldown()));
        policyConfiguration = current;
    }

    private static MovementEnvironment environment(Player player, PaperCollisionSnapshot collision,
                                                   StateTransition transition) {
        int speed = amplifier(player, PotionEffectType.SPEED);
        int jump = amplifier(player, PotionEffectType.JUMP_BOOST);
        boolean ordinary = (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)
                && !player.isFlying() && !player.isGliding() && !player.isSwimming()
                && !player.isInsideVehicle() && !player.isRiptiding() && !player.isSneaking()
                && player.getPose() == Pose.STANDING && !player.isInWater() && !player.isInLava()
                && speed < 0 && jump < 0
                && !player.hasPotionEffect(PotionEffectType.SLOWNESS)
                && !player.hasPotionEffect(PotionEffectType.SLOW_FALLING)
                && !player.hasPotionEffect(PotionEffectType.LEVITATION)
                && !player.hasPotionEffect(PotionEffectType.DOLPHINS_GRACE)
                && closeAttribute(player, Attribute.MOVEMENT_SPEED, 0.1D)
                && closeAttribute(player, Attribute.STEP_HEIGHT, 0.6D)
                && closeAttribute(player, Attribute.GRAVITY, 0.08D)
                && Math.abs(player.getWalkSpeed() - 0.2F) < 1.0E-6F;
        return new MovementEnvironment(collision, Optional.empty(), speed, jump,
                player.hasPotionEffect(PotionEffectType.SLOW_FALLING), player.hasPotionEffect(PotionEffectType.LEVITATION), ordinary);
    }

    private static int amplifier(Player player, PotionEffectType type) {
        var effect = player.getPotionEffect(type);
        return effect == null ? -1 : effect.getAmplifier();
    }

    private static boolean closeAttribute(Player player, Attribute attribute, double expected) {
        var instance = player.getAttribute(attribute);
        return instance != null && Math.abs(instance.getValue() - expected) < 1.0E-6D;
    }

    private static ReplayId replayId() {
        return new ReplayId("R-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT));
    }

    private record PendingEvaluation(String checkId, EvidenceFamily family,
                                     CheckEvaluation evaluation) { }

    record PerformanceSnapshot(ProcessingMetrics.Snapshot movement, ProcessingMetrics.Snapshot collision,
                               ProcessingMetrics.Snapshot reach, ProcessingMetrics.Snapshot mining,
                               ProcessingMetrics.Snapshot combatHistory, ProcessingMetrics.Snapshot evidence,
                               ProcessingMetrics.Snapshot alert) { }
}
