package dev.annihilation.anticheat.common.state;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.common.uncertainty.ConnectionUncertainty;
import dev.annihilation.anticheat.common.uncertainty.TickHealthSnapshot;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record PlayerStateSnapshot(PlayerKey player, long epoch, long lastSequence,
                                  Optional<KinematicState> previous, Optional<KinematicState> current,
                                  List<PendingTeleport> pendingTeleports,
                                  List<PendingVelocity> pendingVelocities,
                                  ConnectionUncertainty uncertainty, TickHealthSnapshot tickHealth,
                                  boolean transition) {
    public PlayerStateSnapshot {
        Objects.requireNonNull(player, "player");
        if (epoch < 0L || lastSequence < -1L) {
            throw new IllegalArgumentException("invalid state epoch/sequence");
        }
        previous = Objects.requireNonNull(previous, "previous");
        current = Objects.requireNonNull(current, "current");
        pendingTeleports = List.copyOf(Objects.requireNonNull(pendingTeleports, "pendingTeleports"));
        pendingVelocities = List.copyOf(Objects.requireNonNull(pendingVelocities, "pendingVelocities"));
        Objects.requireNonNull(uncertainty, "uncertainty");
        Objects.requireNonNull(tickHealth, "tickHealth");
    }
}
