package me.jadehypixel.annihilation.resource;

import org.bukkit.Material;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Counts successfully inserted into the player's inventory.
 */
public final class OreRewardDelivery {
    private final Map<Material, Integer> received;

    OreRewardDelivery(Map<Material, Integer> received) {
        Objects.requireNonNull(received, "received").forEach((material, amount) -> {
            Objects.requireNonNull(material, "received material");
            if (amount < 0) {
                throw new IllegalArgumentException("received amount cannot be negative");
            }
        });
        this.received = Collections.unmodifiableMap(new LinkedHashMap<>(received));
    }

    public Map<Material, Integer> received() {
        return received;
    }

    public int amount(Material material) {
        return received.getOrDefault(Objects.requireNonNull(material, "material"), 0);
    }

    public int total() {
        return received.values().stream().mapToInt(Integer::intValue).sum();
    }
}
