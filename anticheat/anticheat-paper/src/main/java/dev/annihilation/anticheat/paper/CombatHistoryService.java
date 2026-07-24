package dev.annihilation.anticheat.paper;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.observation.AttackObservation;
import dev.annihilation.anticheat.common.state.PlayerStateEngine;
import dev.annihilation.anticheat.common.state.PlayerStateSnapshot;
import dev.annihilation.anticheat.common.uncertainty.TickHealthSnapshot;
import dev.annihilation.anticheat.checks.combat.AxisAlignedBox;
import dev.annihilation.anticheat.checks.combat.CombatSnapshot;
import dev.annihilation.anticheat.checks.combat.ReachContext;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** Main-thread bounded historical snapshots used only for client attack packets. */
final class CombatHistoryService {
    private static final int HISTORY_TICKS = 40;
    private static final int RECONSTRUCTION_TICKS = 6;
    private final Map<Integer, ArrayDeque<CombatSnapshot>> byEntityId = new HashMap<>();
    private String lastContextSummary = "none";

    void capture(Collection<? extends Player> players, PlayerStateEngine engine, TickHealthSnapshot tickHealth) {
        Set<Integer> active = new HashSet<>();
        for (Player player : players) {
            active.add(player.getEntityId());
            engine.snapshot(new PlayerKey(player.getUniqueId()), tickHealth).ifPresent(state -> {
                if (state.current().isEmpty()) return;
                ArrayDeque<CombatSnapshot> history = byEntityId.computeIfAbsent(player.getEntityId(), ignored -> new ArrayDeque<>());
                if (history.size() == HISTORY_TICKS) history.removeFirst();
                history.addLast(snapshot(player, state));
            });
        }
        byEntityId.keySet().removeIf(entityId -> !active.contains(entityId));
    }

    Optional<ReachContext> context(AttackObservation attack, Player attacker, PlayerStateSnapshot state,
                                   List<String> relevantModifiers, double registeredMaximumRange,
                                   boolean unresolvedModifiers) {
        ArrayDeque<CombatSnapshot> targetHistory = byEntityId.get(attack.targetEntityId());
        if (targetHistory == null || targetHistory.isEmpty() || state.current().isEmpty()) {
            lastContextSummary = "unavailable";
            return Optional.empty();
        }
        CombatSnapshot attackerSnapshot = snapshot(attacker, state);
        List<CombatSnapshot> candidates = targetHistory.stream()
                .filter(snapshot -> snapshot.serverTick() <= attack.serverTick()
                        && snapshot.serverTick() >= attack.serverTick() - RECONSTRUCTION_TICKS)
                .toList();
        if (candidates.isEmpty()) {
            lastContextSummary = "no snapshots in bounded six-tick window";
            return Optional.empty();
        }
        var rangeAttribute = attacker.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
        if (rangeAttribute == null) {
            lastContextSummary = "entity interaction range attribute unavailable";
            return Optional.empty();
        }
        double maximumRange = Math.max(rangeAttribute.getValue(), registeredMaximumRange);
        OptionalDouble occlusion = occlusionDistance(attacker, attackerSnapshot, Math.min(16.0D, maximumRange + 6.0D));
        double latencyUncertainty = Math.min(1.0D, state.uncertainty().acknowledgementRttMillis() / 500.0D);
        lastContextSummary = "candidates=" + candidates.size() + " allowedRange=" + maximumRange
                + " occlusion=" + (occlusion.isPresent() ? occlusion.orElseThrow() : "none")
                + " modifiers=" + relevantModifiers;
        return Optional.of(new ReachContext(attackerSnapshot, candidates, maximumRange, occlusion,
                latencyUncertainty, state.uncertainty().score(), relevantModifiers, unresolvedModifiers));
    }

    String lastContextSummary() {
        return lastContextSummary;
    }

    private static CombatSnapshot snapshot(Player player, PlayerStateSnapshot state) {
        var current = state.current().orElseThrow();
        var bukkitBox = player.getBoundingBox();
        double halfWidth = Math.max(0.1D, bukkitBox.getWidthX() / 2.0D);
        double height = Math.max(0.1D, bukkitBox.getHeight());
        double x = current.position().x();
        double y = current.position().y();
        double z = current.position().z();
        AxisAlignedBox box = new AxisAlignedBox(x - halfWidth, y, z - halfWidth,
                x + halfWidth, y + height, z + halfWidth);
        return new CombatSnapshot(state.player(), player.getEntityId(), state.tickHealth().tick(),
                Math.max(0L, state.lastSequence()), current.position(), box, player.getEyeHeight(),
                player.getPose().name(), !state.pendingTeleports().isEmpty(),
                !state.pendingVelocities().isEmpty(), player.isValid() && !player.isDead());
    }

    private static OptionalDouble occlusionDistance(Player player, CombatSnapshot attacker, double maximum) {
        Location eye = new Location(player.getWorld(), attacker.position().x(),
                attacker.position().y() + attacker.eyeHeight(), attacker.position().z());
        Vector direction = direction(attacker.position().yaw(), attacker.position().pitch());
        var result = player.getWorld().rayTraceBlocks(eye, direction, maximum,
                FluidCollisionMode.NEVER, true);
        return result == null || result.getHitPosition() == null
                ? OptionalDouble.empty() : OptionalDouble.of(result.getHitPosition().distance(eye.toVector()));
    }

    private static Vector direction(float yaw, float pitch) {
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(pitch);
        double cosine = Math.cos(pitchRadians);
        return new Vector(-Math.sin(yawRadians) * cosine, -Math.sin(pitchRadians),
                Math.cos(yawRadians) * cosine).normalize();
    }
}
