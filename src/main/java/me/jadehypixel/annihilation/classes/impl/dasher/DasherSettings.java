package me.jadehypixel.annihilation.classes.impl.dasher;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.util.Objects;

public record DasherSettings(
        double minimumDistance,
        double maximumDistance,
        double emeraldMaximumDistance,
        double goldMaximumDistance,
        double cooldownSecondsPerBlock,
        int previewRefreshTicks
) {
    public DasherSettings {
        if (minimumDistance < 0.0D || maximumDistance < minimumDistance) {
            throw new IllegalArgumentException("Blink distance bounds are invalid");
        }
        if (emeraldMaximumDistance < minimumDistance
                || goldMaximumDistance < emeraldMaximumDistance
                || goldMaximumDistance > maximumDistance) {
            throw new IllegalArgumentException("Preview distance bands are invalid");
        }
        if (cooldownSecondsPerBlock < 0.0D) {
            throw new IllegalArgumentException("Cooldown per block cannot be negative");
        }
        if (previewRefreshTicks <= 0) {
            throw new IllegalArgumentException("Preview refresh ticks must be positive");
        }
    }

    public static DasherSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new DasherSettings(
                checked.decimal("blink.minimum-distance-blocks", 5.0D, 0.0D, 100.0D),
                checked.decimal("blink.maximum-distance-blocks", 20.0D, 1.0D, 100.0D),
                checked.decimal("preview.emerald-maximum-distance-blocks", 10.0D, 0.0D, 100.0D),
                checked.decimal("preview.gold-maximum-distance-blocks", 15.0D, 0.0D, 100.0D),
                checked.decimal("blink.cooldown-seconds-per-block", 1.0D, 0.0D, 60.0D),
                checked.integer("preview.refresh-ticks", 2, 1, 100));
    }
}
