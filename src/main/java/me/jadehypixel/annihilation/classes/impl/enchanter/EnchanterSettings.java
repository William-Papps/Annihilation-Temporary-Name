package me.jadehypixel.annihilation.classes.impl.enchanter;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record EnchanterSettings(
        double selfExperienceMultiplier,
        double allyExperienceMultiplier,
        double intensifierRadius,
        Duration intensifierDuration,
        Duration intensifierCooldown,
        double enchantUpgradeChance,
        double shieldHealthThreshold,
        double shieldHealthPerLevel,
        int maximumShieldLevelsPerDamage,
        int particlePeriodTicks,
        int particleCount
) {
    public EnchanterSettings {
        requireMultiplier(selfExperienceMultiplier, "Self experience multiplier");
        requireMultiplier(allyExperienceMultiplier, "Ally experience multiplier");
        if (!Double.isFinite(intensifierRadius) || intensifierRadius <= 0.0D) {
            throw new IllegalArgumentException("Intensifier radius must be positive and finite");
        }
        requirePositive(intensifierDuration, "Intensifier duration");
        requirePositive(intensifierCooldown, "Intensifier cooldown");
        if (!Double.isFinite(enchantUpgradeChance)
                || enchantUpgradeChance < 0.0D
                || enchantUpgradeChance > 1.0D) {
            throw new IllegalArgumentException("Enchant upgrade chance must be between 0 and 1");
        }
        if (!Double.isFinite(shieldHealthThreshold) || shieldHealthThreshold < 0.0D) {
            throw new IllegalArgumentException(
                    "Shield health threshold must be finite and non-negative");
        }
        if (!Double.isFinite(shieldHealthPerLevel) || shieldHealthPerLevel <= 0.0D) {
            throw new IllegalArgumentException(
                    "Shield health per level must be positive and finite");
        }
        if (maximumShieldLevelsPerDamage <= 0) {
            throw new IllegalArgumentException(
                    "Maximum shield levels per damage must be positive");
        }
        if (particlePeriodTicks <= 0 || particleCount <= 0) {
            throw new IllegalArgumentException("Particle settings must be positive");
        }
    }

    public static EnchanterSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new EnchanterSettings(
                checked.decimal("experience.self-multiplier", 2.0D, 0.0D, 100.0D),
                checked.decimal("intensifier.ally-multiplier", 1.25D, 0.0D, 100.0D),
                checked.decimal("intensifier.radius-blocks", 10.0D, 1.0D, 128.0D),
                checked.seconds(
                        "intensifier.duration-seconds",
                        Duration.ofSeconds(30),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "intensifier.cooldown-seconds",
                        Duration.ofSeconds(120),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(30)),
                checked.probability("enchant.upgrade-chance", 0.30D),
                checked.decimal("shield.health-threshold", 7.0D, 0.0D, 2048.0D),
                checked.decimal("shield.health-per-level", 1.0D, 0.01D, 100.0D),
                checked.integer("shield.maximum-levels-per-damage", 30, 1, 10_000),
                checked.integer("particles.period-ticks", 10, 1, 200),
                checked.integer("particles.count", 8, 1, 256));
    }

    private static void requireMultiplier(double multiplier, String name) {
        if (!Double.isFinite(multiplier) || multiplier < 0.0D) {
            throw new IllegalArgumentException(name + " must be finite and non-negative");
        }
    }

    private static void requirePositive(Duration duration, String name) {
        Duration checked = Objects.requireNonNull(duration, "duration");
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }
}
