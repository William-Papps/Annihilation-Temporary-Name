package me.jadehypixel.annihilation.classes.impl.succubus;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record SuccubusSettings(
        double executeHealthFraction,
        Duration abilityCooldown,
        int healthDisplayRefreshTicks
) {
    public static SuccubusSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new SuccubusSettings(
                checked.decimal("execute-health-fraction", 0.30D, 0.01D, 1.0D),
                checked.seconds(
                        "cooldown-seconds",
                        Duration.ofSeconds(60),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                checked.integer("health-display.refresh-ticks", 5, 1, 20));
    }
}
