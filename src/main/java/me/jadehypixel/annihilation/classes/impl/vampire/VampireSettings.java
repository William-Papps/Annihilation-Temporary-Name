package me.jadehypixel.annihilation.classes.impl.vampire;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record VampireSettings(
        double daytimeDrainChance,
        double nighttimeDrainChance,
        double healthTransfer,
        double bloodSenseHorizontalRange,
        double bloodSenseVerticalRange,
        Duration bloodSenseDuration,
        Duration bloodSenseCooldown,
        int dispatchRangeBlocks,
        double dispatchMaximumRearAngleDegrees,
        double dispatchBehindDistance,
        Duration dispatchCooldown,
        Duration deathBatDuration
) {
    public static VampireSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new VampireSettings(
                checked.decimal("passive.daytime-chance", 0.15D, 0.0D, 1.0D),
                checked.decimal("passive.nighttime-chance", 0.30D, 0.0D, 1.0D),
                checked.decimal("passive.health-transfer", 1.0D, 0.0D, 20.0D),
                checked.decimal("blood-sense.horizontal-range-blocks", 10.0D, 0.0D, 100.0D),
                checked.decimal("blood-sense.vertical-range-blocks", 8.0D, 0.0D, 100.0D),
                checked.seconds(
                        "blood-sense.duration-seconds",
                        Duration.ofSeconds(3),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(5)),
                checked.seconds(
                        "blood-sense.cooldown-seconds",
                        Duration.ofSeconds(3),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.integer("dispatch.range-blocks", 30, 1, 100),
                checked.decimal(
                        "dispatch.maximum-rear-angle-degrees",
                        60.0D,
                        0.0D,
                        180.0D),
                checked.decimal("dispatch.behind-distance-blocks", 1.0D, 0.0D, 5.0D),
                checked.seconds(
                        "dispatch.cooldown-seconds",
                        Duration.ofSeconds(40),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "death-bat.duration-seconds",
                        Duration.ofSeconds(8),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(5)));
    }
}
