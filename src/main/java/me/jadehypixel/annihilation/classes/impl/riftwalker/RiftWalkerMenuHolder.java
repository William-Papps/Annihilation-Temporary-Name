package me.jadehypixel.annihilation.classes.impl.riftwalker;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class RiftWalkerMenuHolder implements InventoryHolder {
    private final UUID ownerId;
    private final int page;
    private final int pageCount;
    private final Map<Integer, RiftDestination> destinations;

    RiftWalkerMenuHolder(
            UUID ownerId,
            int page,
            int pageCount,
            Map<Integer, RiftDestination> destinations
    ) {
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.page = page;
        this.pageCount = pageCount;
        this.destinations = Map.copyOf(Objects.requireNonNull(destinations, "destinations"));
    }

    UUID ownerId() {
        return ownerId;
    }

    int page() {
        return page;
    }

    int pageCount() {
        return pageCount;
    }

    Map<Integer, RiftDestination> destinations() {
        return destinations;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}
