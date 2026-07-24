package dev.annihilation.anticheat.checks.combat;

import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldPosition;
import java.util.Objects;

public record CombatSnapshot(PlayerKey player, int entityId, long serverTick, long packetSequence,
                             WorldPosition position, AxisAlignedBox boundingBox, double eyeHeight,
                             String pose, boolean teleportPending, boolean velocityPending,
                             boolean valid) {
    public CombatSnapshot {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(boundingBox, "boundingBox");
        pose = Objects.requireNonNull(pose, "pose").trim();
        if (entityId < 0 || serverTick < 0L || packetSequence < 0L || !Double.isFinite(eyeHeight)
                || eyeHeight <= 0.0D || pose.isEmpty() || pose.length() > 64) {
            throw new IllegalArgumentException("invalid combat snapshot");
        }
    }
}
