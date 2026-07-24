package dev.annihilation.anticheat.paper;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.checks.CheckEvaluation;
import dev.annihilation.anticheat.common.check.CheckResult;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import dev.annihilation.anticheat.common.state.StateTransition;
import dev.annihilation.anticheat.simulation.MovementEnvironment;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;

/** Trusted-test trace capture. It observes only and never changes global check behavior. */
final class CalibrationService {
    private static final int MAXIMUM_SAMPLES = 10_000;
    private final ShadowStorageService storage;
    private final Map<PlayerKey, Session> sessions = new HashMap<>();
    private final Map<String, Session> reportsByName = new HashMap<>();
    private final Map<String, String> diagnostics = new HashMap<>();

    CalibrationService(ShadowStorageService storage) {
        this.storage = Objects.requireNonNull(storage, "storage");
    }

    boolean start(Player player) {
        PlayerKey key = new PlayerKey(player.getUniqueId());
        Session session = new Session(key, player.getName(), Instant.now());
        reportsByName.put(player.getName().toLowerCase(Locale.ROOT), session);
        return sessions.put(key, session) == null;
    }

    Optional<String> stop(Player player) {
        Session session = sessions.remove(new PlayerKey(player.getUniqueId()));
        if (session == null) return Optional.empty();
        String file = session.playerName + "-" + session.started.toEpochMilli() + ".jsonl";
        storage.storeDiagnostic(file, String.join(System.lineSeparator(), session.samples));
        return Optional.of(file);
    }

    boolean isCapturing(PlayerKey player) {
        return sessions.containsKey(player);
    }

    void captureMovement(Player player, MovementObservation observation, StateTransition transition,
                         PaperCollisionSnapshot collision, MovementEnvironment environment,
                         CheckEvaluation evaluation, PlayerContextSnapshot context,
                         List<String> trustedActions) {
        Session session = sessions.get(new PlayerKey(player.getUniqueId()));
        if (session == null || session.samples.size() >= MAXIMUM_SAMPLES) return;
        var state = transition.after();
        var current = state.current().orElse(null);
        if (current == null) return;
        double residual = evaluation.evidence().map(value -> value.residual()).orElse(Double.NaN);
        session.observe("movement", evaluation.result(), residual, state.uncertainty().score(),
                !state.pendingTeleports().isEmpty(), !state.pendingVelocities().isEmpty(),
                collision.availability() != dev.annihilation.anticheat.simulation.collision.CollisionAvailability.AVAILABLE,
                !trustedActions.isEmpty());
        String effects = player.getActivePotionEffects().stream()
                .map(effect -> effect.getType().getKey() + ":" + effect.getAmplifier())
                .sorted().toList().toString();
        String attributes = "movementSpeed=" + attribute(player, Attribute.MOVEMENT_SPEED)
                + ",stepHeight=" + attribute(player, Attribute.STEP_HEIGHT)
                + ",gravity=" + attribute(player, Attribute.GRAVITY)
                + ",movementEfficiency=" + attribute(player, Attribute.MOVEMENT_EFFICIENCY);
        String input = current.input().toString();
        String json = "{" + field("timestamp", Instant.now().toString()) + ","
                + number("sequence", observation.sequence()) + "," + number("serverTick", observation.serverTick()) + ","
                + number("receivedNanos", observation.receivedNanos()) + "," + field("estimatedClientTick", "unconfirmed") + ","
                + field("packetType", observation.packetType()) + "," + bool("positionChanged", observation.positionChanged()) + ","
                + bool("rotationChanged", observation.rotationChanged()) + "," + number("x", current.position().x()) + ","
                + number("y", current.position().y()) + "," + number("z", current.position().z()) + ","
                + number("yaw", current.position().yaw()) + "," + number("pitch", current.position().pitch()) + ","
                + field("input", input) + "," + bool("sprinting", player.isSprinting()) + ","
                + bool("sneaking", player.isSneaking()) + "," + field("pose", player.getPose().name()) + ","
                + bool("onGroundClaim", observation.onGround()) + "," + field("effects", effects) + ","
                + field("attributes", attributes) + "," + field("gameMode", player.getGameMode().name()) + ","
                + field("world", current.position().world().value()) + "," + field("class", context.annihilationClass()) + ","
                + field("team", context.team()) + "," + field("phase", context.phase()) + ","
                + field("activeActions", trustedActions.toString()) + "," + field("collisionSnapshot", collision.snapshotId()) + ","
                + field("collisionAvailability", collision.availability().name()) + ","
                + field("surroundingBlocks", collision.surroundingBlocks().toString()) + ","
                + field("serverVelocity", state.pendingVelocities().toString()) + ","
                + field("teleports", state.pendingTeleports().toString()) + "," + field("result", evaluation.result().name()) + ","
                + number("residual", Double.isFinite(residual) ? residual : -1.0D) + ","
                + number("uncertainty", state.uncertainty().score()) + ","
                + field("uncertaintyReasons", state.uncertainty().reasons().toString()) + ","
                + bool("ordinarySimulationState", environment.ordinaryWalkingMode()) + "}";
        session.samples.add(json);
        session.lastSummary = observation.packetType() + " result=" + evaluation.result()
                + " residual=" + (Double.isFinite(residual) ? String.format(Locale.ROOT, "%.5f", residual) : "n/a")
                + " uncertainty=" + String.format(Locale.ROOT, "%.3f", state.uncertainty().score())
                + " collision=" + collision.availability();
    }

    Optional<String> report(String playerName) {
        Session session = reportsByName.get(playerName.toLowerCase(Locale.ROOT));
        return session == null ? Optional.empty() : Optional.of(session.report());
    }

    Optional<String> debug(String playerName) {
        Session session = reportsByName.get(playerName.toLowerCase(Locale.ROOT));
        return session == null || session.lastSummary == null ? Optional.empty() : Optional.of(session.lastSummary);
    }

    Optional<String> debug(String family, String playerName) {
        if ("movement".equalsIgnoreCase(family)) return debug(playerName);
        return Optional.ofNullable(diagnostics.get(family.toLowerCase(Locale.ROOT) + ":"
                + playerName.toLowerCase(Locale.ROOT)));
    }

    void captureDiagnostic(Player player, String family, CheckEvaluation evaluation, String details) {
        String safeFamily = family.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_");
        String summary = "result=" + evaluation.result() + " maturity=EXPERIMENTAL " + details;
        diagnostics.put(safeFamily + ":" + player.getName().toLowerCase(Locale.ROOT), summary);
        Session session = sessions.get(new PlayerKey(player.getUniqueId()));
        if (session == null || session.samples.size() >= MAXIMUM_SAMPLES) return;
        double residual = evaluation.evidence().map(value -> value.residual()).orElse(Double.NaN);
        session.observe(safeFamily, evaluation.result(), residual, evaluation.evidence()
                        .map(value -> value.uncertainty()).orElse(1.0D), false, false, false, false);
        session.samples.add("{" + field("timestamp", Instant.now().toString()) + ","
                + field("family", safeFamily) + "," + field("result", evaluation.result().name()) + ","
                + field("details", details) + "}");
    }

    private static double attribute(Player player, Attribute type) {
        var attribute = player.getAttribute(type);
        return attribute == null ? Double.NaN : attribute.getValue();
    }

    private static String field(String key, String value) { return quote(key) + ":" + quote(value); }
    private static String number(String key, Number value) { return quote(key) + ":" + value; }
    private static String bool(String key, boolean value) { return quote(key) + ":" + value; }
    private static String quote(String value) {
        return '"' + value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r") + '"';
    }

    private static final class Session {
        private final PlayerKey player;
        private final String playerName;
        private final Instant started;
        private final List<String> samples = new ArrayList<>();
        private final EnumMap<CheckResult, Integer> results = new EnumMap<>(CheckResult.class);
        private final List<Double> residuals = new ArrayList<>();
        private final List<Double> uncertainties = new ArrayList<>();
        private int teleports;
        private int velocities;
        private int collisionMissing;
        private int abilityModifiers;
        private int currentRepeatedEvidence;
        private int highestRepeatedEvidence;
        private String lastAdverseFamily;
        private String lastSummary;

        private Session(PlayerKey player, String playerName, Instant started) {
            this.player = player;
            this.playerName = playerName;
            this.started = started;
        }

        private void observe(String family, CheckResult result, double residual, double uncertainty, boolean teleport,
                             boolean velocity, boolean missingCollision, boolean ability) {
            results.merge(result, 1, Integer::sum);
            if (Double.isFinite(residual)) residuals.add(residual);
            uncertainties.add(uncertainty);
            if (teleport) teleports++;
            if (velocity) velocities++;
            if (missingCollision) collisionMissing++;
            if (ability) abilityModifiers++;
            if (result == CheckResult.SUSPICIOUS || result == CheckResult.INVALID) {
                currentRepeatedEvidence = family.equals(lastAdverseFamily) ? currentRepeatedEvidence + 1 : 1;
                lastAdverseFamily = family;
                highestRepeatedEvidence = Math.max(highestRepeatedEvidence, currentRepeatedEvidence);
            } else if (result == CheckResult.VALID || result == CheckResult.EXEMPT) {
                currentRepeatedEvidence = 0;
                lastAdverseFamily = null;
            }
        }

        private String report() {
            residuals.sort(Comparator.naturalOrder());
            uncertainties.sort(Comparator.naturalOrder());
            return "observations=" + samples.size() + " valid=" + count(CheckResult.VALID)
                    + " suspicious=" + count(CheckResult.SUSPICIOUS) + " invalid=" + count(CheckResult.INVALID)
                    + " inconclusive=" + count(CheckResult.INCONCLUSIVE) + " exempt=" + count(CheckResult.EXEMPT)
                    + " residual[p50/p95/max]=" + distribution(residuals)
                    + " uncertainty[p50/p95/max]=" + distribution(uncertainties)
                    + " teleport=" + teleports + " velocity=" + velocities
                    + " collisionMissing=" + collisionMissing + " abilityModifiers=" + abilityModifiers
                    + " highestRepeatedEvidence=" + highestRepeatedEvidence;
        }

        private int count(CheckResult result) { return results.getOrDefault(result, 0); }
        private static String distribution(List<Double> values) {
            if (values.isEmpty()) return "n/a";
            return String.format(Locale.ROOT, "%.5f/%.5f/%.5f", percentile(values, 0.50D),
                    percentile(values, 0.95D), values.getLast());
        }
        private static double percentile(List<Double> values, double percentile) {
            return values.get(Math.min(values.size() - 1, (int) Math.floor((values.size() - 1) * percentile)));
        }
    }
}
