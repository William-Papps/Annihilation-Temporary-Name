package me.jadehypixel.annihilation.classes.impl.hunter;

import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.team.TeamId;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

record HunterTrap(
        UUID ownerId,
        TeamId ownerTeam,
        HunterTrapType type,
        Set<BlockPosition> blocks
) {
    HunterTrap {
        ownerId = Objects.requireNonNull(ownerId, "ownerId");
        ownerTeam = Objects.requireNonNull(ownerTeam, "ownerTeam");
        type = Objects.requireNonNull(type, "type");
        blocks = Set.copyOf(Objects.requireNonNull(blocks, "blocks"));
        if (blocks.isEmpty()) {
            throw new IllegalArgumentException("A trap must occupy at least one block");
        }
    }
}
