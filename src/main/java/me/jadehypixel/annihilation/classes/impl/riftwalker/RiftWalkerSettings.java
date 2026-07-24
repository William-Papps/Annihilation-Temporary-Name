package me.jadehypixel.annihilation.classes.impl.riftwalker;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record RiftWalkerSettings(
        Duration channelDuration,
        double riftRadius,
        int maximumTravelers,
        Duration weaknessDuration,
        int weaknessLevel,
        Duration cooldownPerTraveler,
        double nexusExclusionRadius,
        double enemyLandDistance,
        int landingHorizontalSearch,
        int landingVerticalSearch,
        int particlePeriodTicks
) {
    public RiftWalkerSettings {
        requirePositive(channelDuration, "Channel duration");
        requirePositive(weaknessDuration, "Weakness duration");
        requirePositive(cooldownPerTraveler, "Cooldown per traveler");
        if (!Double.isFinite(riftRadius) || riftRadius <= 0.0D
                || !Double.isFinite(nexusExclusionRadius) || nexusExclusionRadius <= 0.0D
                || !Double.isFinite(enemyLandDistance) || enemyLandDistance <= 0.0D) {
            throw new IllegalArgumentException("Rift distances must be finite and positive");
        }
        if (maximumTravelers <= 0 || weaknessLevel <= 0
                || landingHorizontalSearch < 0 || landingVerticalSearch < 0
                || particlePeriodTicks <= 0) {
            throw new IllegalArgumentException("Rift integer settings are invalid");
        }
    }

    public static RiftWalkerSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new RiftWalkerSettings(
                checked.seconds(
                        "rift.channel-seconds",
                        Duration.ofSeconds(10),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(2)),
                checked.decimal("rift.radius-blocks", 3.0D, 0.25D, 32.0D),
                checked.integer("rift.maximum-travelers", 4, 1, 64),
                checked.seconds(
                        "rift.weakness-seconds",
                        Duration.ofSeconds(5),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.integer("rift.weakness-level", 2, 1, 10),
                checked.seconds(
                        "rift.cooldown-per-traveler-seconds",
                        Duration.ofSeconds(30),
                        Duration.ZERO,
                        Duration.ofHours(1)),
                checked.decimal("destination.nexus-exclusion-radius-blocks", 16.0D, 1.0D, 256.0D),
                checked.decimal("destination.enemy-land-distance-blocks", 32.0D, 1.0D, 256.0D),
                checked.integer("destination.horizontal-search-blocks", 4, 0, 32),
                checked.integer("destination.vertical-search-blocks", 6, 0, 64),
                checked.integer("presentation.particle-period-ticks", 5, 1, 200));
    }

    int channelTicks() {
        return durationTicks(channelDuration);
    }

    int weaknessTicks() {
        return durationTicks(weaknessDuration);
    }

    int weaknessAmplifier() {
        return weaknessLevel - 1;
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
