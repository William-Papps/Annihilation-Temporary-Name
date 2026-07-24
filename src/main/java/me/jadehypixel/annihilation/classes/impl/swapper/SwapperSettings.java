package me.jadehypixel.annihilation.classes.impl.swapper;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record SwapperSettings(
        int targetRangeBlocks,
        Duration absorptionDuration,
        Duration targetSlownessDuration,
        Duration targetFallImmunity,
        Duration targetSwapImmunity,
        Duration abilityCooldown
) {
    public static SwapperSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new SwapperSettings(
                checked.integer("target.range-blocks", 20, 1, 100),
                checked.seconds(
                        "effects.absorption-seconds",
                        Duration.ofSeconds(5),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.seconds(
                        "effects.target-slowness-seconds",
                        Duration.ofSeconds(3),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.seconds(
                        "effects.target-fall-immunity-seconds",
                        Duration.ofSeconds(10),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.seconds(
                        "target.swap-immunity-seconds",
                        Duration.ofSeconds(3),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.seconds(
                        "cooldown-seconds",
                        Duration.ofSeconds(20),
                        Duration.ZERO,
                        Duration.ofMinutes(5)));
    }
}
