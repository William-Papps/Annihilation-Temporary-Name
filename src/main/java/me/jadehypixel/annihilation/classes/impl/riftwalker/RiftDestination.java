package me.jadehypixel.annihilation.classes.impl.riftwalker;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.Objects;
import java.util.UUID;

record RiftDestination(Type type, UUID playerId, TeamId teamId) {
    RiftDestination {
        type = Objects.requireNonNull(type, "type");
        if (type == Type.PLAYER && (playerId == null || teamId != null)) {
            throw new IllegalArgumentException("Player destinations require only a player ID");
        }
        if (type != Type.PLAYER && (playerId != null || teamId == null)) {
            throw new IllegalArgumentException("Team destinations require only a team ID");
        }
    }

    static RiftDestination player(UUID playerId) {
        return new RiftDestination(Type.PLAYER, Objects.requireNonNull(playerId, "playerId"), null);
    }

    static RiftDestination base(TeamId teamId) {
        return new RiftDestination(Type.BASE, null, Objects.requireNonNull(teamId, "teamId"));
    }

    static RiftDestination enemyLand(TeamId teamId) {
        return new RiftDestination(
                Type.ENEMY_LAND, null, Objects.requireNonNull(teamId, "teamId"));
    }

    enum Type {
        PLAYER,
        BASE,
        ENEMY_LAND
    }
}
