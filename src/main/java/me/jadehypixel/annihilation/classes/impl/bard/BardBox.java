package me.jadehypixel.annihilation.classes.impl.bard;

import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.block.data.BlockData;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

final class BardBox {
    private final UUID ownerId;
    private final TeamId ownerTeam;
    private final BlockPosition position;
    private final BlockData originalBlockData;
    private final String gameInstanceId;
    private BardSong activeSong;
    private double particleRadius = 1.0D;

    BardBox(
            UUID ownerId,
            TeamId ownerTeam,
            BlockPosition position,
            BlockData originalBlockData,
            String gameInstanceId
    ) {
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.ownerTeam = Objects.requireNonNull(ownerTeam, "ownerTeam");
        this.position = Objects.requireNonNull(position, "position");
        this.originalBlockData = Objects.requireNonNull(
                originalBlockData, "originalBlockData").clone();
        this.gameInstanceId = Objects.requireNonNull(
                gameInstanceId, "gameInstanceId");
    }

    UUID ownerId() {
        return ownerId;
    }

    TeamId ownerTeam() {
        return ownerTeam;
    }

    BlockPosition position() {
        return position;
    }

    BlockData originalBlockData() {
        return originalBlockData.clone();
    }

    String gameInstanceId() {
        return gameInstanceId;
    }

    Optional<BardSong> activeSong() {
        return Optional.ofNullable(activeSong);
    }

    void select(BardSong song) {
        activeSong = Objects.requireNonNull(song, "song");
        particleRadius = 1.0D;
    }

    double nextParticleRadius(double maximumRadius) {
        double current = particleRadius;
        particleRadius += 2.0D;
        if (particleRadius > maximumRadius) {
            particleRadius = 1.0D;
        }
        return current;
    }
}
