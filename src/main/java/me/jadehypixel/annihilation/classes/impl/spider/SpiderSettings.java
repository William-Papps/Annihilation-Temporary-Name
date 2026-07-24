package me.jadehypixel.annihilation.classes.impl.spider;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record SpiderSettings(
        Duration vineLifetime,
        int vineScanPeriodTicks,
        int vineHorizontalRadius,
        int vineVerticalBelow,
        int vineVerticalAbove,
        Duration webLifetime,
        Duration webThrowCooldown,
        Duration projectileLifetime,
        int activeWebLimit,
        int behindDistance,
        int pyramidRadius,
        double landingHealth,
        Duration absorptionDuration,
        Duration regenerationDuration,
        int landingEffectLevel
) {
    public SpiderSettings {
        requirePositive(vineLifetime, "Vine lifetime");
        requirePositive(webLifetime, "Web lifetime");
        requirePositive(webThrowCooldown, "Web throw cooldown");
        requirePositive(projectileLifetime, "Projectile lifetime");
        requirePositive(absorptionDuration, "Absorption duration");
        requirePositive(regenerationDuration, "Regeneration duration");
        if (vineScanPeriodTicks <= 0 || vineHorizontalRadius < 0
                || vineVerticalBelow < 0 || vineVerticalAbove < 0) {
            throw new IllegalArgumentException("Wall Climb scan settings are invalid");
        }
        if (activeWebLimit <= 0 || behindDistance <= 0 || pyramidRadius <= 0) {
            throw new IllegalArgumentException("Web settings must be positive");
        }
        if (!Double.isFinite(landingHealth) || landingHealth <= 0.0D) {
            throw new IllegalArgumentException("Landing health must be finite and positive");
        }
        if (landingEffectLevel <= 0) {
            throw new IllegalArgumentException("Landing effect level must be positive");
        }
    }

    public static SpiderSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new SpiderSettings(
                checked.seconds(
                        "wall-climb.vine-lifetime-seconds",
                        Duration.ofSeconds(10),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(5)),
                checked.integer("wall-climb.scan-period-ticks", 5, 1, 1_200),
                checked.integer("wall-climb.horizontal-radius-blocks", 1, 0, 8),
                checked.integer("wall-climb.vertical-below-blocks", 0, 0, 8),
                checked.integer("wall-climb.vertical-above-blocks", 2, 0, 8),
                checked.seconds(
                        "web.deployed-lifetime-seconds",
                        Duration.ofSeconds(20),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "web.throw-cooldown-seconds",
                        Duration.ofSeconds(4),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(5)),
                checked.seconds(
                        "web.projectile-lifetime-seconds",
                        Duration.ofSeconds(10),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(5)),
                checked.integer("web.active-limit", 4, 1, 64),
                checked.integer("web.behind-distance-blocks", 2, 1, 16),
                checked.integer("web.pyramid-radius-blocks", 1, 1, 8),
                checked.decimal("landing-grace.remaining-health", 2.0D, 0.01D, 2_048.0D),
                checked.seconds(
                        "landing-grace.absorption-seconds",
                        Duration.ofSeconds(10),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "landing-grace.regeneration-seconds",
                        Duration.ofSeconds(20),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.integer("landing-grace.effect-level", 1, 1, 10));
    }

    int vineLifetimeTicks() {
        return durationTicks(vineLifetime);
    }

    int webLifetimeTicks() {
        return durationTicks(webLifetime);
    }

    int projectileLifetimeTicks() {
        return durationTicks(projectileLifetime);
    }

    int absorptionTicks() {
        return durationTicks(absorptionDuration);
    }

    int regenerationTicks() {
        return durationTicks(regenerationDuration);
    }

    int landingEffectAmplifier() {
        return landingEffectLevel - 1;
    }

    private static int durationTicks(Duration duration) {
        return Math.toIntExact(Math.max(1L, (duration.toMillis() + 49L) / 50L));
    }

    private static void requirePositive(Duration duration, String name) {
        Duration checked = Objects.requireNonNull(duration, "duration");
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }
}
