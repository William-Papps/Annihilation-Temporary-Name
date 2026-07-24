package dev.annihilation.anticheat.common.integration;

import dev.annihilation.anticheat.api.AbilityWindowRequest;
import dev.annihilation.anticheat.api.AnticheatIntegration;
import dev.annihilation.anticheat.api.BlockInteractionModifierRequest;
import dev.annihilation.anticheat.api.CollisionModifierRequest;
import dev.annihilation.anticheat.api.ForcedRotationRequest;
import dev.annihilation.anticheat.api.InventoryActionRequest;
import dev.annihilation.anticheat.api.MovementModifierRequest;
import dev.annihilation.anticheat.api.MiningModifierRequest;
import dev.annihilation.anticheat.api.CombatModifierRequest;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.PlayerContextRequest;
import dev.annihilation.anticheat.api.PlayerRisk;
import dev.annihilation.anticheat.api.TeleportRequest;
import dev.annihilation.anticheat.api.TrustedActionHandle;
import dev.annihilation.anticheat.api.TrustedServerAction;
import dev.annihilation.anticheat.api.VelocityRequest;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import dev.annihilation.anticheat.common.evidence.PlayerContextSnapshot;

public final class DefaultAnticheatIntegration implements AnticheatIntegration {
    private final TrustedActionRegistry actions;
    private final Map<PlayerKey, PlayerRisk> risks = new ConcurrentHashMap<>();
    private final Map<PlayerKey, PlayerContextSnapshot> contexts = new ConcurrentHashMap<>();

    public DefaultAnticheatIntegration(TrustedActionRegistry actions) {
        this.actions = Objects.requireNonNull(actions, "actions");
    }

    @Override
    public TrustedActionHandle recordTeleport(TeleportRequest request) {
        return submitTrustedServerAction(request);
    }

    @Override
    public TrustedActionHandle recordVelocity(VelocityRequest request) {
        return submitTrustedServerAction(request);
    }

    @Override
    public TrustedActionHandle registerMovementModifier(MovementModifierRequest request) {
        return submitTrustedServerAction(request);
    }

    @Override
    public TrustedActionHandle registerCollisionModifier(CollisionModifierRequest request) {
        return submitTrustedServerAction(request);
    }

    @Override
    public TrustedActionHandle registerAbilityWindow(AbilityWindowRequest request) {
        return submitTrustedServerAction(request);
    }

    @Override
    public TrustedActionHandle recordForcedRotation(ForcedRotationRequest request) {
        return submitTrustedServerAction(request);
    }

    @Override
    public TrustedActionHandle recordInventoryAction(InventoryActionRequest request) {
        return submitTrustedServerAction(request);
    }

    @Override
    public TrustedActionHandle recordBlockInteractionModifier(BlockInteractionModifierRequest request) {
        return submitTrustedServerAction(request);
    }

    @Override
    public TrustedActionHandle registerMiningModifier(MiningModifierRequest request) {
        return submitTrustedServerAction(request);
    }

    @Override
    public TrustedActionHandle registerCombatModifier(CombatModifierRequest request) {
        return submitTrustedServerAction(request);
    }

    @Override
    public TrustedActionHandle submitTrustedServerAction(TrustedServerAction action) {
        return actions.register(Objects.requireNonNull(action, "action"));
    }

    @Override
    public PlayerRisk queryPlayerRisk(PlayerKey player) {
        return risks.getOrDefault(Objects.requireNonNull(player, "player"), PlayerRisk.clear());
    }

    @Override
    public void updatePlayerContext(PlayerContextRequest request) {
        Objects.requireNonNull(request, "request");
        contexts.put(request.player(), new PlayerContextSnapshot(request.playerName(),
                request.annihilationClass(), request.team(), request.matchPhase(), request.matchId(),
                request.mapName(), System.nanoTime()));
    }

    public PlayerContextSnapshot context(PlayerKey player, String fallbackName) {
        return contexts.getOrDefault(Objects.requireNonNull(player, "player"),
                PlayerContextSnapshot.unknown(fallbackName, System.nanoTime()));
    }

    public java.util.List<TrustedServerAction> activeActions(PlayerKey player) {
        return actions.active(Objects.requireNonNull(player, "player"));
    }

    public java.util.List<dev.annihilation.anticheat.api.ActiveTrustedAction> activeActionViews(PlayerKey player) {
        return actions.activeViews(Objects.requireNonNull(player, "player"));
    }

    public void clear(PlayerKey player) {
        Objects.requireNonNull(player, "player");
        actions.clear(player);
        contexts.remove(player);
        risks.remove(player);
    }

    public void publishRisk(PlayerKey player, PlayerRisk risk) {
        risks.put(Objects.requireNonNull(player, "player"), Objects.requireNonNull(risk, "risk"));
    }
}
