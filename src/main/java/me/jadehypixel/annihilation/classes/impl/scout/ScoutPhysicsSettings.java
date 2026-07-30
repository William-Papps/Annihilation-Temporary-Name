package me.jadehypixel.annihilation.classes.impl.scout;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.util.Objects;

/** Owner-calibrated grapple values; Shotbow does not publish its velocity constants. */
public record ScoutPhysicsSettings(
        double horizontalBasePull,
        double horizontalDistanceScaling,
        double verticalBasePull,
        double positiveHeightScaling,
        double negativeHeightScaling,
        double momentumMultiplier,
        double maximumHorizontalSpeed,
        double maximumUpwardSpeed,
        double maximumDownwardSpeed
) {
    static ScoutPhysicsSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new ScoutPhysicsSettings(
                checked.decimal("grapple.physics.horizontal-base-pull", 0.25D, 0.0D, 10.0D),
                checked.decimal(
                        "grapple.physics.horizontal-distance-scaling",
                        0.16D,
                        0.0D,
                        10.0D),
                checked.decimal(
                        "grapple.physics.vertical-base-pull",
                        0.15D,
                        -10.0D,
                        10.0D),
                checked.decimal(
                        "grapple.physics.positive-height-scaling",
                        0.12D,
                        0.0D,
                        10.0D),
                checked.decimal(
                        "grapple.physics.negative-height-scaling",
                        0.05D,
                        0.0D,
                        10.0D),
                checked.decimal("grapple.physics.momentum-multiplier", 0.5D, 0.0D, 10.0D),
                checked.decimal("grapple.physics.maximum-horizontal-speed", 2.0D, 0.01D, 20.0D),
                checked.decimal("grapple.physics.maximum-upward-speed", 1.5D, 0.01D, 20.0D),
                checked.decimal("grapple.physics.maximum-downward-speed", 0.6D, 0.01D, 20.0D));
    }
}
