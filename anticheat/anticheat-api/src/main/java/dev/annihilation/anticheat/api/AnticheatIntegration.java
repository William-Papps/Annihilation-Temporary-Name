package dev.annihilation.anticheat.api;

public interface AnticheatIntegration {
    TrustedActionHandle recordTeleport(TeleportRequest request);

    TrustedActionHandle recordVelocity(VelocityRequest request);

    TrustedActionHandle registerMovementModifier(MovementModifierRequest request);

    TrustedActionHandle registerCollisionModifier(CollisionModifierRequest request);

    TrustedActionHandle registerAbilityWindow(AbilityWindowRequest request);

    TrustedActionHandle recordForcedRotation(ForcedRotationRequest request);

    TrustedActionHandle recordInventoryAction(InventoryActionRequest request);

    TrustedActionHandle recordBlockInteractionModifier(BlockInteractionModifierRequest request);

    TrustedActionHandle registerMiningModifier(MiningModifierRequest request);

    TrustedActionHandle registerCombatModifier(CombatModifierRequest request);

    TrustedActionHandle submitTrustedServerAction(TrustedServerAction action);

    void updatePlayerContext(PlayerContextRequest request);

    PlayerRisk queryPlayerRisk(PlayerKey player);
}
