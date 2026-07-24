package me.jadehypixel.annihilation.classes.impl.neptune;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record NeptuneSettings(
        Duration frozenBlockLifetime,
        int cardinalForwardReach,
        int diagonalForwardReach,
        int backwardReach,
        int halfWidth,
        Duration tidebringerCooldown,
        int riptideLevel,
        int loyaltyLevel,
        Duration projectileTrackingLifetime,
        Duration curseDuration,
        int cursePulseCount,
        double curseTotalDamage,
        int swimRefreshPeriodTicks,
        int swimEffectDurationTicks,
        int dolphinsGraceLevel
) {
    public NeptuneSettings {
        requirePositive(frozenBlockLifetime, "Frozen-block lifetime");
        requirePositive(tidebringerCooldown, "Tidebringer cooldown");
        requirePositive(projectileTrackingLifetime, "Projectile tracking lifetime");
        requirePositive(curseDuration, "Curse duration");
        if (cardinalForwardReach <= 0 || diagonalForwardReach <= 0
                || backwardReach < 0 || halfWidth < 0) {
            throw new IllegalArgumentException("Ground Freeze dimensions are invalid");
        }
        if (riptideLevel <= 0 || loyaltyLevel <= 0) {
            throw new IllegalArgumentException("Tidebringer enchantment levels must be positive");
        }
        if (cursePulseCount <= 0 || curseTotalDamage <= 0.0D
                || !Double.isFinite(curseTotalDamage)) {
            throw new IllegalArgumentException("Curse damage settings must be positive");
        }
        if (swimRefreshPeriodTicks <= 0 || swimEffectDurationTicks <= 0
                || dolphinsGraceLevel <= 0) {
            throw new IllegalArgumentException("Swimming-buff settings must be positive");
        }
    }

    public static NeptuneSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new NeptuneSettings(
                checked.seconds(
                        "ground-freeze.block-lifetime-seconds",
                        Duration.ofSeconds(3),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(1)),
                checked.integer("ground-freeze.cardinal-forward-blocks", 8, 1, 32),
                checked.integer("ground-freeze.diagonal-forward-blocks", 6, 1, 32),
                checked.integer("ground-freeze.backward-blocks", 2, 0, 32),
                checked.integer("ground-freeze.half-width-blocks", 3, 0, 32),
                checked.seconds(
                        "tidebringer.cooldown-seconds",
                        Duration.ofSeconds(20),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.integer("tidebringer.riptide-level", 3, 1, 10),
                checked.integer("tidebringer.loyalty-level", 1, 1, 10),
                checked.seconds(
                        "tidebringer.projectile-tracking-seconds",
                        Duration.ofSeconds(30),
                        Duration.ofSeconds(1),
                        Duration.ofMinutes(5)),
                checked.seconds(
                        "curse.duration-seconds",
                        Duration.ofSeconds(8),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(5)),
                checked.integer("curse.pulse-count", 8, 1, 1_000),
                checked.decimal("curse.total-damage", 6.0D, 0.01D, 2_048.0D),
                checked.integer("swimming.refresh-period-ticks", 5, 1, 1_200),
                checked.integer("swimming.effect-duration-ticks", 10, 1, 1_200),
                checked.integer("swimming.dolphins-grace-level", 1, 1, 10));
    }

    double curseDamagePerPulse() {
        return curseTotalDamage / cursePulseCount;
    }

    private static void requirePositive(Duration duration, String name) {
        Duration checked = Objects.requireNonNull(duration, "duration");
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }
}
