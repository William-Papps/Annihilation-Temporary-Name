package me.jadehypixel.annihilation.classes.impl.ninja;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record NinjaSettings(
        Duration smokeCooldown,
        Duration smokeFuse,
        Duration smokeFieldDuration,
        double smokeRadius,
        int smokeEnemyEffectLevel,
        Duration smokeEnemyEffectDuration,
        int smokeSpeedLevel,
        Duration smokeSpeedLinger,
        Duration shurikenCooldown,
        Duration shurikenReturnDelay,
        Duration shurikenProjectileLifetime,
        int shurikenProjectilesPerVolley,
        double shurikenDamage,
        double shurikenVelocity,
        double shurikenSpreadDegrees,
        double physicalKnockback,
        double magicKnockback,
        double shurikenVerticalKnockback,
        Duration magicSlownessDuration,
        Duration magicPoisonDuration,
        Duration ascensionToggleLock,
        int ascensionJumpLevel
) {
    public NinjaSettings {
        requireNonNegative(smokeCooldown, "Smoke cooldown");
        requireNonNegative(smokeFuse, "Smoke fuse");
        requirePositive(smokeFieldDuration, "Smoke field duration");
        requirePositive(smokeRadius, "Smoke radius");
        requirePositive(smokeEnemyEffectLevel, "Smoke enemy-effect level");
        requirePositive(smokeEnemyEffectDuration, "Smoke enemy-effect duration");
        requirePositive(smokeSpeedLevel, "Smoke Speed level");
        requireNonNegative(smokeSpeedLinger, "Smoke Speed linger");
        requireNonNegative(shurikenCooldown, "Shuriken cooldown");
        requireNonNegative(shurikenReturnDelay, "Shuriken return delay");
        requirePositive(shurikenProjectileLifetime, "Shuriken projectile lifetime");
        requirePositive(shurikenProjectilesPerVolley, "Shuriken projectile count");
        requirePositive(shurikenDamage, "Shuriken damage");
        requirePositive(shurikenVelocity, "Shuriken velocity");
        requireRange(shurikenSpreadDegrees, 0.0D, 90.0D, "Shuriken spread");
        requireRange(physicalKnockback, 0.0D, 10.0D, "Physical knockback");
        requireRange(magicKnockback, 0.0D, 10.0D, "Magic knockback");
        requireRange(shurikenVerticalKnockback, 0.0D, 10.0D, "Vertical knockback");
        requirePositive(magicSlownessDuration, "Magic Slowness duration");
        requirePositive(magicPoisonDuration, "Magic Poison duration");
        requireNonNegative(ascensionToggleLock, "Ascension toggle lock");
        requirePositive(ascensionJumpLevel, "Ascension Jump Boost level");
    }

    public static NinjaSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new NinjaSettings(
                seconds(checked, "smoke.cooldown-seconds", 40, 0, 3_600),
                seconds(checked, "smoke.fuse-seconds", 2, 0, 60),
                seconds(checked, "smoke.field-duration-seconds", 4, 1, 60),
                checked.decimal("smoke.radius-blocks", 7.0D, 0.1D, 100.0D),
                checked.integer("smoke.enemy-effect-level", 2, 1, 256),
                seconds(checked, "smoke.enemy-effect-duration-seconds", 4, 1, 60),
                checked.integer("smoke.speed-level", 2, 1, 256),
                seconds(checked, "smoke.speed-linger-seconds", 2, 0, 60),
                seconds(checked, "shuriken.cooldown-seconds", 2, 0, 60),
                seconds(checked, "shuriken.return-delay-seconds", 15, 0, 300),
                seconds(checked, "shuriken.projectile-lifetime-seconds", 10, 1, 300),
                checked.integer("shuriken.projectiles-per-volley", 3, 1, 32),
                checked.decimal("shuriken.damage", 1.0D, 0.01D, 1_000.0D),
                checked.decimal("shuriken.velocity", 1.6D, 0.01D, 10.0D),
                checked.decimal("shuriken.spread-degrees", 5.0D, 0.0D, 90.0D),
                checked.decimal("shuriken.physical-knockback", 0.65D, 0.0D, 10.0D),
                checked.decimal("shuriken.magic-knockback", 0.15D, 0.0D, 10.0D),
                checked.decimal("shuriken.vertical-knockback", 0.18D, 0.0D, 10.0D),
                seconds(checked, "shuriken.magic-slowness-seconds", 3, 1, 60),
                seconds(checked, "shuriken.magic-poison-seconds", 2, 1, 60),
                seconds(checked, "ascension.toggle-lock-seconds", 5, 0, 60),
                checked.integer("ascension.jump-boost-level", 2, 1, 256));
    }

    private static Duration seconds(
            ClassConfig config,
            String key,
            long defaultSeconds,
            long minimumSeconds,
            long maximumSeconds
    ) {
        return config.seconds(
                key,
                Duration.ofSeconds(defaultSeconds),
                Duration.ofSeconds(minimumSeconds),
                Duration.ofSeconds(maximumSeconds));
    }

    private static void requirePositive(double value, String name) {
        if (!Double.isFinite(value) || value <= 0.0D) {
            throw new IllegalArgumentException(name + " must be finite and positive");
        }
    }

    private static void requireRange(double value, double minimum, double maximum, String name) {
        if (!Double.isFinite(value) || value < minimum || value > maximum) {
            throw new IllegalArgumentException(
                    name + " must be between " + minimum + " and " + maximum);
        }
    }

    private static void requirePositive(int value, String name) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static void requirePositive(Duration value, String name) {
        Duration checked = Objects.requireNonNull(value, name);
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static void requireNonNegative(Duration value, String name) {
        if (Objects.requireNonNull(value, name).isNegative()) {
            throw new IllegalArgumentException(name + " cannot be negative");
        }
    }
}
