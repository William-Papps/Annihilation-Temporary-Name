package me.jadehypixel.annihilation.classes.impl.tank;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record TankSettings(
        double maximumStamina,
        double damageToStaminaScale,
        double minimumStaminaDrain,
        double staminaRecoveryPerSecond,
        double phalanxRadius,
        Duration devastatingEdgeCharge,
        Duration devastatingEdgeWindow,
        double devastatingEdgeMultiplier,
        Duration shieldChargeCooldown,
        double shieldChargeDistance,
        double shieldChargeVelocity,
        int shieldChargeMaximumTicks,
        double shieldChargeHitRadius,
        double shieldChargeDamage,
        Duration shieldChargeConfusionDuration,
        int shieldChargeConfusionAmplifier,
        double shieldChargeKnockback,
        double shieldChargeVerticalKnockback
) {
    public TankSettings {
        requirePositive(maximumStamina, "Maximum stamina");
        requirePositive(damageToStaminaScale, "Damage-to-stamina scale");
        requirePositive(minimumStaminaDrain, "Minimum stamina drain");
        requirePositive(staminaRecoveryPerSecond, "Stamina recovery");
        requirePositive(phalanxRadius, "Phalanx radius");
        requirePositive(devastatingEdgeCharge, "Devastating Edge charge");
        requirePositive(devastatingEdgeWindow, "Devastating Edge window");
        requirePositive(devastatingEdgeMultiplier, "Devastating Edge multiplier");
        requireNonNegative(shieldChargeCooldown, "Shield Charge cooldown");
        requirePositive(shieldChargeDistance, "Shield Charge distance");
        requirePositive(shieldChargeVelocity, "Shield Charge velocity");
        if (shieldChargeMaximumTicks <= 0) {
            throw new IllegalArgumentException("Shield Charge maximum ticks must be positive");
        }
        requirePositive(shieldChargeHitRadius, "Shield Charge hit radius");
        requireNonNegative(shieldChargeDamage, "Shield Charge damage");
        requirePositive(shieldChargeConfusionDuration, "Shield Charge confusion duration");
        if (shieldChargeConfusionAmplifier < 0) {
            throw new IllegalArgumentException("Confusion amplifier cannot be negative");
        }
        requireNonNegative(shieldChargeKnockback, "Shield Charge knockback");
        requireNonNegative(shieldChargeVerticalKnockback, "Shield Charge vertical knockback");
    }

    public static TankSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new TankSettings(
                checked.decimal("stance.maximum-stamina", 30.0D, 1.0D, 10_000.0D),
                checked.decimal("stance.damage-to-stamina-scale", 1.0D, 0.01D, 100.0D),
                checked.decimal("stance.minimum-drain-per-hit", 1.0D, 0.01D, 10_000.0D),
                checked.decimal("stance.recovery-per-second", 1.0D, 0.01D, 10_000.0D),
                checked.decimal("stance.phalanx-radius-blocks", 5.0D, 0.1D, 100.0D),
                checked.seconds(
                        "devastating-edge.charge-seconds",
                        Duration.ofSeconds(5),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "devastating-edge.hit-window-seconds",
                        Duration.ofSeconds(5),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.decimal("devastating-edge.damage-multiplier", 2.0D, 0.01D, 100.0D),
                checked.seconds(
                        "shield-charge.cooldown-seconds",
                        Duration.ofSeconds(60),
                        Duration.ZERO,
                        Duration.ofHours(1)),
                checked.decimal("shield-charge.distance-blocks", 9.0D, 0.1D, 100.0D),
                checked.decimal("shield-charge.velocity", 1.1D, 0.01D, 10.0D),
                checked.integer("shield-charge.maximum-ticks", 20, 1, 200),
                checked.decimal("shield-charge.hit-radius-blocks", 1.5D, 0.1D, 20.0D),
                checked.decimal("shield-charge.damage", 4.0D, 0.0D, 2_048.0D),
                checked.seconds(
                        "shield-charge.confusion-seconds",
                        Duration.ofSeconds(5),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.integer("shield-charge.confusion-level", 1, 1, 256) - 1,
                checked.decimal("shield-charge.knockback", 1.2D, 0.0D, 10.0D),
                checked.decimal("shield-charge.vertical-knockback", 0.35D, 0.0D, 10.0D));
    }

    int devastatingEdgeChargeTicks() {
        return durationTicks(devastatingEdgeCharge);
    }

    int devastatingEdgeWindowTicks() {
        return durationTicks(devastatingEdgeWindow);
    }

    int shieldChargeConfusionTicks() {
        return durationTicks(shieldChargeConfusionDuration);
    }

    private static int durationTicks(Duration duration) {
        return Math.toIntExact((duration.toMillis() + 49L) / 50L);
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

    private static void requirePositive(Duration duration, String name) {
        Duration checked = Objects.requireNonNull(duration, "duration");
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static void requireNonNegative(Duration duration, String name) {
        if (Objects.requireNonNull(duration, "duration").isNegative()) {
            throw new IllegalArgumentException(name + " cannot be negative");
        }
    }
}
