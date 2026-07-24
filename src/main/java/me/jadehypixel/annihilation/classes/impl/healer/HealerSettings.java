package me.jadehypixel.annihilation.classes.impl.healer;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;

public record HealerSettings(
        double areaRadius,
        int areaMaxTargets,
        Duration areaRegenerationDuration,
        Duration areaHealerRegenerationDuration,
        Duration areaCooldown,
        Duration areaWeaknessDuration,
        int directRangeBlocks,
        double directHealAmount,
        Duration directCooldown,
        Duration directWeaknessDuration,
        int experiencePerPlayer,
        double healthDisplayRadius,
        int healthDisplayRefreshTicks
) {
    public static HealerSettings from(ClassConfig config) {
        return new HealerSettings(
                config.decimal("area.radius", 6.0D, 1.0D, 32.0D),
                config.integer("area.max-targets", 3, 1, 16),
                config.seconds(
                        "area.regeneration-duration-seconds",
                        Duration.ofSeconds(3),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(1)),
                config.seconds(
                        "area.healer-regeneration-duration-seconds",
                        Duration.ofMillis(1_500),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(1)),
                config.seconds(
                        "area.cooldown-seconds",
                        Duration.ofSeconds(15),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                config.seconds(
                        "area.weakness-duration-seconds",
                        Duration.ofSeconds(5),
                        Duration.ZERO,
                        Duration.ofMinutes(2)),
                config.integer("direct.range-blocks", 10, 1, 64),
                config.decimal("direct.heal-amount", 15.0D, 0.1D, 100.0D),
                config.seconds(
                        "direct.cooldown-seconds",
                        Duration.ofSeconds(45),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                config.seconds(
                        "direct.weakness-duration-seconds",
                        Duration.ofSeconds(15),
                        Duration.ZERO,
                        Duration.ofMinutes(2)),
                config.integer("experience-per-player", 2, 0, 100),
                config.decimal("health-display.radius", 10.0D, 1.0D, 64.0D),
                config.integer("health-display.refresh-ticks", 5, 1, 20));
    }
}
