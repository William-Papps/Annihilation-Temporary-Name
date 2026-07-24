package me.jadehypixel.annihilation.classes.impl.lumberjack;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record LumberjackSettings(
        double extraLogChance,
        double axeBonusDamage,
        Duration bruteForceDuration,
        Duration bruteForceCooldown,
        int woodGoldDurabilityDamage,
        int stoneDurabilityDamage,
        int ironDurabilityDamage,
        int diamondNetheriteDurabilityDamage
) {
    public static LumberjackSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        Duration duration = checked.seconds(
                "brute-force.duration-seconds",
                Duration.ofSeconds(15),
                Duration.ZERO,
                Duration.ofMinutes(5));
        Duration cooldown = checked.seconds(
                "brute-force.cooldown-seconds",
                Duration.ofSeconds(45),
                Duration.ZERO,
                Duration.ofMinutes(30));
        if (cooldown.compareTo(duration) < 0) {
            throw new IllegalArgumentException(
                    "classes.lumberjack.brute-force.cooldown-seconds cannot be shorter than its duration");
        }
        return new LumberjackSettings(
                checked.probability("extra-log-chance", 0.80D),
                checked.decimal("axe-bonus-damage", 1.0D, 0.0D, 100.0D),
                duration,
                cooldown,
                checked.integer("brute-force.armor-damage.wood-gold", 3, 0, 10_000),
                checked.integer("brute-force.armor-damage.stone", 6, 0, 10_000),
                checked.integer("brute-force.armor-damage.iron", 9, 0, 10_000),
                checked.integer("brute-force.armor-damage.diamond-netherite", 12, 0, 10_000));
    }
}
