package me.jadehypixel.annihilation.classes.impl.tinkerer;

import me.jadehypixel.annihilation.classes.object.BlockPosition;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.block.data.BlockData;

import java.util.Objects;
import java.util.UUID;

record TinkererPad(
        UUID ownerId,
        TeamId ownerTeam,
        TinkererPadType type,
        BlockPosition base,
        BlockPosition plate,
        BlockData originalBase,
        BlockData originalPlate
) {
    TinkererPad {
        ownerId = Objects.requireNonNull(ownerId, "ownerId");
        ownerTeam = Objects.requireNonNull(ownerTeam, "ownerTeam");
        type = Objects.requireNonNull(type, "type");
        base = Objects.requireNonNull(base, "base");
        plate = Objects.requireNonNull(plate, "plate");
        originalBase = Objects.requireNonNull(originalBase, "originalBase").clone();
        originalPlate = Objects.requireNonNull(originalPlate, "originalPlate").clone();
    }

    @Override
    public BlockData originalBase() {
        return originalBase.clone();
    }

    @Override
    public BlockData originalPlate() {
        return originalPlate.clone();
    }
}
