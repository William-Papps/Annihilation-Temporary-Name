package me.jadehypixel.annihilation.classes.impl.thor;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record ThorSettings(
        double radius,
        double magicDamage,
        Duration resistanceDuration,
        Duration cooldown
) {
    public static ThorSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new ThorSettings(
                checked.decimal("hammer.radius", 10.0D, 0.0D, 100.0D),
                checked.decimal("hammer.magic-damage", 5.0D, 0.0D, 1_000.0D),
                checked.seconds(
                        "hammer.resistance-seconds",
                        Duration.ofSeconds(20),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "hammer.cooldown-seconds",
                        Duration.ofSeconds(40),
                        Duration.ZERO,
                        Duration.ofMinutes(30)));
    }
}
