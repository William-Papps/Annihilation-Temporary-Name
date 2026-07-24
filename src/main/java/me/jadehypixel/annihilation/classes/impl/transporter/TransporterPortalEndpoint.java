package me.jadehypixel.annihilation.classes.impl.transporter;

import me.jadehypixel.annihilation.classes.object.BlockPosition;
import org.bukkit.block.data.BlockData;

import java.util.Objects;
import java.util.UUID;

final class TransporterPortalEndpoint {
    private final BlockPosition position;
    private final BlockData originalData;
    private String name;
    private UUID hologramId;

    TransporterPortalEndpoint(BlockPosition position, BlockData originalData) {
        this.position = Objects.requireNonNull(position, "position");
        this.originalData = Objects.requireNonNull(originalData, "originalData").clone();
    }

    BlockPosition position() {
        return position;
    }

    BlockData originalData() {
        return originalData.clone();
    }

    String name() {
        return name;
    }

    void name(String suppliedName) {
        name = suppliedName;
    }

    UUID hologramId() {
        return hologramId;
    }

    void hologramId(UUID suppliedHologramId) {
        hologramId = suppliedHologramId;
    }
}
