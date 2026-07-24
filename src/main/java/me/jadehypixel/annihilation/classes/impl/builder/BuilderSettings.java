package me.jadehypixel.annihilation.classes.impl.builder;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public record BuilderSettings(
        Duration resourceDropCooldown,
        Map<BuilderResource, Integer> resourceMaximums,
        double delayingBlockChance,
        Duration placementExperienceCooldown,
        int placementExperience,
        int cacheProductionAmount,
        int cacheProductionPeriodTicks,
        int cacheCapacity,
        Duration cacheBreakCooldown,
        Duration stashDuration,
        int stashRetryPeriodTicks,
        double delayingRadius,
        Duration delayingDuration,
        int delayingAmplifier,
        int engineerDelayingAmplifier,
        double friendlyPlacementDistance,
        double enemyPlacementDistance
) {
    public BuilderSettings {
        requirePositive(resourceDropCooldown, "Resource Drop cooldown");
        requirePositive(placementExperienceCooldown, "Placement XP cooldown");
        requirePositive(cacheBreakCooldown, "Cache break cooldown");
        requirePositive(stashDuration, "Stash duration");
        requirePositive(delayingDuration, "Delaying duration");
        resourceMaximums = Map.copyOf(Objects.requireNonNull(
                resourceMaximums, "resourceMaximums"));
        if (resourceMaximums.size() != BuilderResource.values().length
                || resourceMaximums.values().stream().anyMatch(value -> value == null || value <= 0)) {
            throw new IllegalArgumentException("Every Builder resource needs a positive maximum");
        }
        requireProbability(delayingBlockChance, "Delaying Block chance");
        if (placementExperience <= 0 || cacheProductionAmount <= 0
                || cacheProductionPeriodTicks <= 0 || cacheCapacity <= 0
                || stashRetryPeriodTicks <= 0) {
            throw new IllegalArgumentException("Builder counts and task periods must be positive");
        }
        if (delayingAmplifier < 0 || engineerDelayingAmplifier < 0) {
            throw new IllegalArgumentException("Mining Fatigue amplifiers cannot be negative");
        }
        requirePositiveFinite(delayingRadius, "Delaying radius");
        requirePositiveFinite(friendlyPlacementDistance, "Friendly placement distance");
        requirePositiveFinite(enemyPlacementDistance, "Enemy placement distance");
    }

    public static BuilderSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        EnumMap<BuilderResource, Integer> maximums = new EnumMap<>(BuilderResource.class);
        for (BuilderResource resource : BuilderResource.values()) {
            maximums.put(resource, checked.integer(
                    "resource-drop.maximums." + resource.configKey(),
                    resource.officialMaximum(),
                    1,
                    2_304));
        }
        return new BuilderSettings(
                checked.seconds(
                        "resource-drop.cooldown-seconds",
                        Duration.ofSeconds(90),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(30)),
                maximums,
                checked.probability("resource-drop.delaying-block-chance", 0.30D),
                checked.seconds(
                        "placement-xp.cooldown-seconds",
                        Duration.ofMillis(1_500),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(1)),
                checked.integer("placement-xp.amount", 2, 1, 10_000),
                checked.integer("cache.production-amount", 10, 1, 960),
                checked.integer("cache.production-period-ticks", 60, 1, 72_000),
                checked.integer("cache.capacity", 960, 1, 100_000),
                checked.seconds(
                        "cache.break-cooldown-seconds",
                        Duration.ofSeconds(45),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(30)),
                checked.seconds(
                        "cache.stash-seconds",
                        Duration.ofSeconds(60),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(30)),
                checked.integer("cache.stash-retry-period-ticks", 10, 1, 1_200),
                checked.decimal("delaying-block.radius-blocks", 5.0D, 0.1D, 128.0D),
                checked.seconds(
                        "delaying-block.duration-seconds",
                        Duration.ofSeconds(8),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.integer("delaying-block.mining-fatigue-amplifier", 1, 0, 255),
                checked.integer("delaying-block.engineer-mining-fatigue-amplifier", 0, 0, 255),
                checked.decimal("delaying-block.friendly-spacing-blocks", 8.0D, 0.1D, 128.0D),
                checked.decimal("delaying-block.enemy-spacing-blocks", 3.0D, 0.1D, 128.0D));
    }

    int maximum(BuilderResource resource) {
        return resourceMaximums.get(Objects.requireNonNull(resource, "resource"));
    }

    private static void requireProbability(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0D || value > 1.0D) {
            throw new IllegalArgumentException(name + " must be between 0 and 1");
        }
    }

    private static void requirePositiveFinite(double value, String name) {
        if (!Double.isFinite(value) || value <= 0.0D) {
            throw new IllegalArgumentException(name + " must be positive and finite");
        }
    }

    private static void requirePositive(Duration duration, String name) {
        Duration checked = Objects.requireNonNull(duration, "duration");
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }
}
