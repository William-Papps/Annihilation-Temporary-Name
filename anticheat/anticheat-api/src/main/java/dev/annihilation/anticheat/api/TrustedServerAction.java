package dev.annihilation.anticheat.api;

public sealed interface TrustedServerAction permits TeleportRequest, VelocityRequest,
        MovementModifierRequest, CollisionModifierRequest, AbilityWindowRequest,
        ForcedRotationRequest, InventoryActionRequest, BlockInteractionModifierRequest,
        MiningModifierRequest, CombatModifierRequest {
    PlayerKey player();

    ActionSource source();

    ActionLifetime lifetime();
}
