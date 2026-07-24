package me.jadehypixel.annihilation.classes.impl.bard;

import me.jadehypixel.annihilation.classes.object.BlockPosition;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.Objects;
import java.util.UUID;

final class BardMenuHolder implements InventoryHolder {
    private final UUID viewerId;
    private final UUID ownerId;
    private final BlockPosition position;

    BardMenuHolder(UUID viewerId, UUID ownerId, BlockPosition position) {
        this.viewerId = Objects.requireNonNull(viewerId, "viewerId");
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.position = Objects.requireNonNull(position, "position");
    }

    UUID viewerId() {
        return viewerId;
    }

    UUID ownerId() {
        return ownerId;
    }

    BlockPosition position() {
        return position;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}
