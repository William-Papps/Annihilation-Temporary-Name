package dev.annihilation.anticheat.common.observation;

import dev.annihilation.anticheat.api.PlayerKey;

public sealed interface PacketObservation permits MovementObservation, InputObservation,
        TeleportConfirmObservation, ServerTeleportObservation, VelocityObservation, LifecycleObservation,
        PacketAnomalyObservation, AttackObservation, DigObservation, HeldItemObservation {
    PlayerKey player();

    long epoch();

    long sequence();

    long receivedNanos();

    long serverTick();
}
