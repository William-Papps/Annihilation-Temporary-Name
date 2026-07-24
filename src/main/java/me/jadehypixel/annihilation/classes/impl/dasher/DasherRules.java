package me.jadehypixel.annihilation.classes.impl.dasher;

import org.bukkit.Material;

import java.time.Duration;
import java.util.Objects;
import java.util.Set;

final class DasherRules {
    private static final Set<Material> FIXED_FORBIDDEN_LANDINGS = Set.of(
            Material.GLASS,
            Material.BRICKS,
            Material.BRICK_STAIRS,
            Material.BRICK_SLAB,
            Material.IRON_BARS,
            Material.NETHER_BRICK_FENCE);

    private DasherRules() {
    }

    static boolean isDistanceAllowed(double distance, DasherSettings settings) {
        return Double.isFinite(distance)
                && distance >= settings.minimumDistance()
                && distance <= settings.maximumDistance();
    }

    static boolean isForbiddenLanding(Material material) {
        Material checked = Objects.requireNonNull(material, "material");
        return FIXED_FORBIDDEN_LANDINGS.contains(checked)
                || checked.name().endsWith("_STAINED_GLASS")
                || isWoodenFence(checked);
    }

    static Material previewMaterial(double distance, DasherSettings settings) {
        if (!isDistanceAllowed(distance, settings)) {
            throw new IllegalArgumentException("Distance is outside Blink range");
        }
        if (distance <= settings.emeraldMaximumDistance()) {
            return Material.EMERALD_BLOCK;
        }
        if (distance <= settings.goldMaximumDistance()) {
            return Material.GOLD_BLOCK;
        }
        return Material.DIAMOND_BLOCK;
    }

    static Duration cooldown(double distance, DasherSettings settings) {
        if (!isDistanceAllowed(distance, settings)) {
            throw new IllegalArgumentException("Distance is outside Blink range");
        }
        double seconds = distance * settings.cooldownSecondsPerBlock();
        if (!Double.isFinite(seconds) || seconds > Long.MAX_VALUE) {
            throw new IllegalArgumentException("Blink cooldown is too large");
        }
        return Duration.ofSeconds((long) Math.ceil(seconds));
    }

    private static boolean isWoodenFence(Material material) {
        String name = material.name();
        return name.endsWith("_FENCE") && material != Material.NETHER_BRICK_FENCE;
    }
}
