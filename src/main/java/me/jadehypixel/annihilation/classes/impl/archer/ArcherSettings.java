package me.jadehypixel.annihilation.classes.impl.archer;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;

public record ArcherSettings(
        Duration rainCooldown,
        double rainRadius,
        int rainArrowCount,
        double rainSpawnHeight,
        double rainTargetRange,
        int indicatorPeriodTicks,
        Duration poisonCooldown,
        double poisonCloudRadius,
        Duration poisonCloudDuration,
        Duration poisonEffectDuration,
        int poisonCloudWaitTicks
) {
    public static ArcherSettings from(ClassConfig config) {
        return new ArcherSettings(
                config.seconds(
                        "rain.cooldown-seconds",
                        Duration.ofSeconds(30),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                config.decimal("rain.radius", 4.0D, 1.0D, 12.0D),
                config.integer("rain.arrow-count", 16, 4, 64),
                config.decimal("rain.spawn-height", 10.0D, 3.0D, 30.0D),
                config.decimal("rain.target-range", 50.0D, 5.0D, 100.0D),
                config.integer("rain.indicator-period-ticks", 5, 1, 20),
                config.seconds(
                        "poison.cooldown-seconds",
                        Duration.ofSeconds(50),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                config.decimal("poison.cloud-radius", 3.0D, 0.5D, 10.0D),
                config.seconds(
                        "poison.cloud-duration-seconds",
                        Duration.ofSeconds(30),
                        Duration.ofSeconds(1),
                        Duration.ofMinutes(2)),
                config.seconds(
                        "poison.effect-duration-seconds",
                        Duration.ofSeconds(10),
                        Duration.ofSeconds(1),
                        Duration.ofMinutes(2)),
                config.integer("poison.cloud-wait-ticks", 10, 0, 40));
    }
}
