package me.jadehypixel.annihilation.classes.impl.scout;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.util.Objects;

/** Owner-calibrated grapple values; Shotbow does not publish its velocity constants. */
public record ScoutPhysicsSettings(
        double horizontalMultiplier,
        double verticalDifferenceMultiplier,
        double upwardDifferenceBonusMultiplier,
        double distanceVerticalMultiplier,
        double verticalBoost,
        double momentumMultiplier,
        double maximumSpeed
) {
    static ScoutPhysicsSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new ScoutPhysicsSettings(
                checked.decimal("grapple.physics.horizontal-multiplier", 0.26D, 0.0D, 10.0D),
                checked.decimal(
                        "grapple.physics.vertical-difference-multiplier",
                        0.04D,
                        -10.0D,
                        10.0D),
                checked.decimal(
                        "grapple.physics.upward-difference-bonus-multiplier",
                        0.06D,
                        0.0D,
                        10.0D),
                checked.decimal(
                        "grapple.physics.distance-vertical-multiplier",
                        0.0167D,
                        -10.0D,
                        10.0D),
                checked.decimal("grapple.physics.vertical-boost", 0.15D, -10.0D, 10.0D),
                checked.decimal("grapple.physics.momentum-multiplier", 0.5D, 0.0D, 10.0D),
                checked.decimal("grapple.physics.maximum-speed", 2.5D, 0.01D, 20.0D));
    }
}
