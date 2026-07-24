package me.jadehypixel.annihilation.classes.impl.hunter;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record HunterSettings(
        Duration trapCooldown,
        int trapFootprintRadius,
        long trapParticlePeriodTicks,
        int freezeSlownessLevel,
        Duration freezeDuration,
        double blastDamage,
        double blastHorizontalKnockback,
        double blastVerticalKnockback,
        int decayWitherLevel,
        Duration decayDuration,
        int levitationLevel,
        int levitationSlownessLevel,
        Duration levitationDuration,
        Duration flurryCooldown,
        double flurryRadius,
        double flurryDamage,
        Duration flurryLifetime,
        Duration flurryCooldownReductionPerHit,
        Duration flurryGlowDuration,
        double flurryHorizontalKnockback,
        double flurryVerticalKnockback
) {
    public HunterSettings {
        requireNonNegative(trapCooldown, "Trap cooldown");
        requireRange(trapFootprintRadius, 0, 8, "Trap footprint radius");
        requireRange(trapParticlePeriodTicks, 1L, 1_200L, "Trap particle period");
        requirePositive(freezeSlownessLevel, "Freeze Slowness level");
        requirePositive(freezeDuration, "Freeze duration");
        requireNonNegative(blastDamage, "Blast damage");
        requireRange(blastHorizontalKnockback, 0.0D, 10.0D, "Blast horizontal knockback");
        requireRange(blastVerticalKnockback, 0.0D, 10.0D, "Blast vertical knockback");
        requirePositive(decayWitherLevel, "Decay Wither level");
        requirePositive(decayDuration, "Decay duration");
        requirePositive(levitationLevel, "Levitation level");
        requirePositive(levitationSlownessLevel, "Levitation Slowness level");
        requirePositive(levitationDuration, "Levitation duration");
        requireNonNegative(flurryCooldown, "Flurry cooldown");
        requirePositive(flurryRadius, "Flurry radius");
        requireNonNegative(flurryDamage, "Flurry damage");
        requirePositive(flurryLifetime, "Flurry lifetime");
        requireNonNegative(flurryCooldownReductionPerHit, "Flurry cooldown reduction");
        requirePositive(flurryGlowDuration, "Flurry glow duration");
        requireRange(flurryHorizontalKnockback, 0.0D, 10.0D, "Flurry horizontal knockback");
        requireRange(flurryVerticalKnockback, 0.0D, 10.0D, "Flurry vertical knockback");
    }

    public static HunterSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new HunterSettings(
                seconds(checked, "traps.cooldown-seconds", 40, 0, 3_600),
                checked.integer("traps.footprint-radius", 1, 0, 8),
                checked.integer("traps.particle-period-ticks", 10, 1, 1_200),
                checked.integer("traps.freeze.slowness-level", 2, 1, 256),
                seconds(checked, "traps.freeze.duration-seconds", 10, 1, 300),
                checked.decimal("traps.blast.damage", 4.0D, 0.0D, 1_000.0D),
                checked.decimal("traps.blast.horizontal-knockback", 1.65D, 0.0D, 10.0D),
                checked.decimal("traps.blast.vertical-knockback", 0.65D, 0.0D, 10.0D),
                checked.integer("traps.decay.wither-level", 2, 1, 256),
                seconds(checked, "traps.decay.duration-seconds", 8, 1, 300),
                checked.integer("traps.levitation.levitation-level", 1, 1, 256),
                checked.integer("traps.levitation.slowness-level", 1, 1, 256),
                seconds(checked, "traps.levitation.duration-seconds", 8, 1, 300),
                seconds(checked, "flurry.cooldown-seconds", 50, 0, 3_600),
                checked.decimal("flurry.radius-blocks", 10.0D, 0.1D, 100.0D),
                checked.decimal("flurry.damage", 12.0D, 0.0D, 1_000.0D),
                seconds(checked, "flurry.lifetime-seconds", 20, 1, 300),
                seconds(checked, "flurry.cooldown-reduction-per-hit-seconds", 5, 0, 300),
                seconds(checked, "flurry.glow-seconds", 5, 1, 300),
                checked.decimal("flurry.horizontal-knockback", 0.75D, 0.0D, 10.0D),
                checked.decimal("flurry.vertical-knockback", 0.25D, 0.0D, 10.0D));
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

    private static void requirePositive(int value, String name) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static void requirePositive(double value, String name) {
        if (!Double.isFinite(value) || value <= 0.0D) {
            throw new IllegalArgumentException(name + " must be finite and positive");
        }
    }

    private static void requireNonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0D) {
            throw new IllegalArgumentException(name + " must be finite and non-negative");
        }
    }

    private static void requireRange(double value, double minimum, double maximum, String name) {
        if (!Double.isFinite(value) || value < minimum || value > maximum) {
            throw new IllegalArgumentException(name + " must be between " + minimum + " and " + maximum);
        }
    }

    private static void requireRange(long value, long minimum, long maximum, String name) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(name + " must be between " + minimum + " and " + maximum);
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
