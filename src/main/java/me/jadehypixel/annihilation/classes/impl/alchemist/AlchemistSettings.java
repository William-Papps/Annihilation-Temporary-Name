package me.jadehypixel.annihilation.classes.impl.alchemist;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record AlchemistSettings(
        Duration tomeCooldown,
        int tomeMinimumRewards,
        int tomeMaximumRewards,
        TomeWeights tomeWeights,
        double standBrewTimeMultiplier,
        int cauldronWaterLevelsConsumed,
        PotionDurations potionDurations
) {
    public static AlchemistSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        int minimumRewards = checked.integer("tome.minimum-rewards", 1, 1, 9);
        int maximumRewards = checked.integer("tome.maximum-rewards", 3, 1, 9);
        if (maximumRewards < minimumRewards) {
            throw new IllegalArgumentException(
                    "classes.alchemist.tome.maximum-rewards cannot be less than minimum-rewards");
        }

        TomeWeights weights = new TomeWeights(
                checked.integer("tome.weights.very-common", 32, 0, 100),
                checked.integer("tome.weights.common", 28, 0, 100),
                checked.integer("tome.weights.uncommon", 15, 0, 100),
                checked.integer("tome.weights.rare", 7, 0, 100),
                checked.integer("tome.weights.extremely-rare", 3, 0, 100),
                checked.integer("tome.weights.junk", 15, 0, 100));

        return new AlchemistSettings(
                checked.seconds(
                        "tome.cooldown-seconds",
                        Duration.ofSeconds(90),
                        Duration.ZERO,
                        Duration.ofMinutes(30)),
                minimumRewards,
                maximumRewards,
                weights,
                checked.decimal("stand.brew-time-multiplier", 0.5D, 0.01D, 1.0D),
                checked.integer("enhanced.cauldron-water-levels-consumed", 1, 1, 3),
                new PotionDurations(
                        duration(checked, "speed", 80),
                        duration(checked, "strength", 80),
                        duration(checked, "regeneration", 80),
                        duration(checked, "invisibility", 1_200),
                        duration(checked, "slowness", 90),
                        duration(checked, "weakness", 180)));
    }

    private static Duration duration(ClassConfig config, String potion, int defaultSeconds) {
        return config.seconds(
                "enhanced.duration-seconds." + potion,
                Duration.ofSeconds(defaultSeconds),
                Duration.ofSeconds(1),
                Duration.ofHours(1));
    }

    record TomeWeights(
            int veryCommon,
            int common,
            int uncommon,
            int rare,
            int extremelyRare,
            int junk
    ) {
        TomeWeights {
            int total = Math.addExact(
                    Math.addExact(Math.addExact(veryCommon, common), Math.addExact(uncommon, rare)),
                    Math.addExact(extremelyRare, junk));
            if (total != 100) {
                throw new IllegalArgumentException(
                        "Alchemist Tome weights must total 100 (were " + total + ")");
            }
        }
    }

    record PotionDurations(
            Duration speed,
            Duration strength,
            Duration regeneration,
            Duration invisibility,
            Duration slowness,
            Duration weakness
    ) {
        PotionDurations {
            Objects.requireNonNull(speed, "speed");
            Objects.requireNonNull(strength, "strength");
            Objects.requireNonNull(regeneration, "regeneration");
            Objects.requireNonNull(invisibility, "invisibility");
            Objects.requireNonNull(slowness, "slowness");
            Objects.requireNonNull(weakness, "weakness");
        }
    }
}
