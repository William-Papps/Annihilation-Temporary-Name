package me.jadehypixel.annihilation.resource;

import org.bukkit.Material;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable item amounts prepared for one mined ore block.
 */
public final class OreRewardPlan {
    private final Map<Material, Integer> rewards;

    private OreRewardPlan(Map<Material, Integer> rewards) {
        this.rewards = Collections.unmodifiableMap(new LinkedHashMap<>(rewards));
    }

    public static OreRewardPlan of(Material material, int amount) {
        validate(material, amount);
        return new OreRewardPlan(Map.of(material, amount));
    }

    public Map<Material, Integer> rewards() {
        return rewards;
    }

    public int amount(Material material) {
        return rewards.getOrDefault(Objects.requireNonNull(material, "material"), 0);
    }

    public OreRewardPlan withAmount(Material material, int amount) {
        validate(material, amount);
        Map<Material, Integer> changed = new LinkedHashMap<>(rewards);
        changed.put(material, amount);
        return new OreRewardPlan(changed);
    }

    public OreRewardPlan plus(Material material, int amount) {
        validate(material, amount);
        Map<Material, Integer> changed = new LinkedHashMap<>(rewards);
        changed.merge(material, amount, Math::addExact);
        return new OreRewardPlan(changed);
    }

    private static void validate(Material material, int amount) {
        Material checked = Objects.requireNonNull(material, "material");
        if (checked.isAir()) {
            throw new IllegalArgumentException("reward material cannot be air");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("reward amount must be positive");
        }
    }
}
