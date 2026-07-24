package dev.annihilation.anticheat.bridge;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.alert.AlertAggregator;
import dev.annihilation.anticheat.common.alert.AlertEvent;
import dev.annihilation.anticheat.common.alert.AlertPolicy;
import dev.annihilation.anticheat.common.alert.BoundedAlertOutbox;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.BoundedEvidenceRepository;
import dev.annihilation.anticheat.common.evidence.CheckMaturity;
import dev.annihilation.anticheat.common.evidence.EvidenceAccumulator;
import dev.annihilation.anticheat.common.evidence.EvidencePolicy;
import dev.annihilation.anticheat.common.evidence.EvidenceRecord;
import dev.annihilation.anticheat.common.evidence.ReplayId;
import dev.annihilation.anticheat.common.evidence.ShadowEvidence;
import dev.annihilation.anticheat.common.integration.DefaultAnticheatIntegration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.Player;

final class BridgeDetectionService {
    private final Server server;
    private final Supplier<BridgeConfiguration> configuration;
    private final DefaultAnticheatIntegration integration;
    private final GrimFlagIngress ingress;
    private final BoundedEvidenceRepository repository;
    private final BoundedAlertOutbox outbox;
    private final StaffAlertPublisher staffAlerts;
    private final BridgeEvidenceStorage storage;
    private final TrustedActionPolicy trustedActionPolicy = new TrustedActionPolicy();
    private final EvidenceAccumulator accumulator;
    private final AtomicLong accepted = new AtomicLong();
    private final AtomicLong suppressed = new AtomicLong();
    private final Map<DetectionFamily, Long> suppressedByFamily =
            new EnumMap<>(DetectionFamily.class);
    private AlertAggregator staffAggregator;
    private AlertAggregator discordAggregator;

    BridgeDetectionService(
            Server server,
            Supplier<BridgeConfiguration> configuration,
            DefaultAnticheatIntegration integration,
            GrimFlagIngress ingress,
            BoundedEvidenceRepository repository,
            BoundedAlertOutbox outbox,
            StaffAlertPublisher staffAlerts,
            BridgeEvidenceStorage storage) {
        this.server = server;
        this.configuration = configuration;
        this.integration = integration;
        this.ingress = ingress;
        this.repository = repository;
        this.outbox = outbox;
        this.staffAlerts = staffAlerts;
        this.storage = storage;
        BridgeConfiguration.EvidenceSettings settings = configuration.get().evidence();
        accumulator = new EvidenceAccumulator(new EvidencePolicy(
                settings.halfLife(), settings.mediumScore(), settings.highScore(),
                settings.criticalScore()));
        for (DetectionFamily family : DetectionFamily.values()) {
            suppressedByFamily.put(family, 0L);
        }
        reloadPolicies();
    }

    void tick() {
        for (GrimFlagObservation observation
                : ingress.drain(configuration.get().maximumDrainPerTick())) {
            process(observation, false);
        }
        Instant now = Instant.now();
        for (AlertEvent event : staffAggregator.flushDue(now)) {
            staffAlerts.publish(event);
        }
        if (configuration.get().discord().enabled()) {
            for (AlertEvent event : discordAggregator.flushDue(now)) {
                outbox.publish(event);
            }
        }
    }

    void reloadPolicies() {
        BridgeConfiguration config = configuration.get();
        staffAggregator = new AlertAggregator(new AlertPolicy(
                config.staffAlerts().minimumSeverity(),
                config.staffAlerts().duplicateWindow(),
                config.staffAlerts().playerCooldown(),
                config.staffAlerts().checkCooldown()));
        discordAggregator = new AlertAggregator(new AlertPolicy(
                config.discord().minimumSeverity(),
                config.staffAlerts().duplicateWindow(),
                config.staffAlerts().playerCooldown(),
                config.staffAlerts().checkCooldown()));
    }

    ShadowEvidence submitTestAlert(Player player, String bridgeVersion) {
        GrimFlagObservation observation = new GrimFlagObservation(
                player.getUniqueId(),
                player.getName(),
                "TEST",
                DetectionFamily.MOVEMENT,
                "Administrator requested end-to-end test alert",
                1.0D,
                player.getPing(),
                false,
                false,
                "bridge-" + bridgeVersion,
                Instant.now());
        return process(observation, true).orElseThrow();
    }

    Optional<ShadowEvidence> process(GrimFlagObservation observation, boolean testAlert) {
        PlayerKey playerKey = new PlayerKey(observation.playerId());
        List<dev.annihilation.anticheat.api.TrustedServerAction> actions =
                integration.activeActions(playerKey);
        TrustedActionPolicy.Decision decision = trustedActionPolicy.evaluate(
                observation.family(), actions);
        if (!testAlert && decision.suppressed()) {
            suppressed.incrementAndGet();
            suppressedByFamily.compute(observation.family(),
                    (family, count) -> count == null ? 1L : count + 1L);
            return Optional.empty();
        }
        Player player = server.getPlayer(observation.playerId());
        WorldPosition position = position(player);
        var context = integration.context(playerKey, observation.playerName());
        String checkId = testAlert ? "bridge_test" : checkId(observation.family());
        List<String> activeActionDescriptions = actions.stream()
                .map(TrustedActionPolicy::describe)
                .toList();
        Map<String, Double> observed = Map.of(
                "reportedEngineViolation", observation.reportedViolations());
        String explanation = testAlert
                ? "Administrator-generated pipeline test; no player behavior was evaluated."
                : "Grim " + observation.checkName() + " reported: " + observation.verbose()
                + (observation.nativePreventionEnabled()
                ? ". Targeted packet prevention was enabled; the bridge recorded the evidence."
                : ". The bridge cancelled the Grim flag and recorded evidence only.");
        EvidenceRecord record = new EvidenceRecord(
                playerKey,
                checkId,
                1,
                observation.observedAt(),
                currentTick(),
                accepted.get() + 1L,
                CheckResult.INVALID,
                position,
                observed,
                Map.of(),
                0.0D,
                0.0D,
                List.of(),
                activeActionDescriptions,
                observation.transactionPing(),
                0.0D,
                tickMillis(),
                context.annihilationClass(),
                context.phase(),
                bounded(explanation, 512));
        ReplayId noReplay = new ReplayId("R-" + compact(UUID.randomUUID()));
        ShadowEvidence evidence = accumulator.accumulate(
                record,
                context,
                noReplay,
                CheckMaturity.EXPERIMENTAL,
                observation.family().evidenceFamily(),
                observation.nativePreventionEnabled()
                        ? "targeted packet prevention enabled; setback disabled"
                        : "evidence only; setback disabled",
                observation.nativePreventionEnabled()
                        ? "Reach/FastBreak packet cancellation enabled"
                        : "packet modification disabled",
                testAlert ? "AnnihilationAnticheatBridge" : "GrimAC",
                observation.engineVersion(),
                observation.verbose());
        accepted.incrementAndGet();
        repository.add(evidence);
        storage.store(evidence);
        Instant now = Instant.now();
        staffAggregator.accept(evidence, now).ifPresent(staffAlerts::publish);
        BridgeConfiguration.DiscordSettings discord = configuration.get().discord();
        if (discord.enabled() && BridgeDiscordAlertPolicy.permits(
                evidence.severity(),
                evidence.family(),
                evidence.violationLevel(),
                discord,
                testAlert)) {
            if (testAlert) {
                outbox.publish(new AlertEvent(evidence, 0L, now));
            } else {
                discordAggregator.accept(evidence, now).ifPresent(outbox::publish);
            }
        }
        return Optional.of(evidence);
    }

    BoundedEvidenceRepository repository() {
        return repository;
    }

    Snapshot snapshot() {
        return new Snapshot(accepted.get(), suppressed.get(),
                Map.copyOf(suppressedByFamily), repository.size());
    }

    private long currentTick() {
        return Math.max(0L, server.getCurrentTick());
    }

    private double tickMillis() {
        double[] tps = server.getTPS();
        double oneMinute = tps.length == 0 ? 20.0D : Math.max(0.1D, tps[0]);
        return Math.min(10_000.0D, 1_000.0D / oneMinute);
    }

    private static WorldPosition position(Player player) {
        if (player == null) {
            return new WorldPosition(new WorldKey("unknown"), 0.0D, 0.0D, 0.0D,
                    0.0F, 0.0F);
        }
        Location location = player.getLocation();
        return new WorldPosition(
                new WorldKey(location.getWorld().getKey().toString()),
                location.getX(),
                location.getY(),
                location.getZ(),
                location.getYaw(),
                location.getPitch());
    }

    private static String checkId(DetectionFamily family) {
        return switch (family) {
            case MOVEMENT -> "grim_simulation";
            case REACH -> "grim_reach";
            case FAST_BREAK -> "grim_fastbreak";
        };
    }

    private static String compact(UUID id) {
        return id.toString().replace("-", "").substring(0, 16)
                .toUpperCase(Locale.ROOT);
    }

    private static String bounded(String value, int maximum) {
        return value.length() <= maximum ? value : value.substring(0, maximum - 3) + "...";
    }

    record Snapshot(
            long accepted,
            long suppressed,
            Map<DetectionFamily, Long> suppressedByFamily,
            int retainedEvidence) {
    }
}
