package me.jadehypixel.annihilation.classes.impl.farmer;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record FarmerSettings(
        double abilityRadius,
        Duration feastCooldown,
        float feastSaturation,
        Duration famineCooldown,
        Duration famineDuration,
        int famineMinimumFood,
        double foodBonusChance,
        double foodHealing,
        float foodSaturation,
        double usefulDropChance,
        double appleDropChance,
        double tallGrassDropChance,
        Duration cropProtection
) {
    public FarmerSettings {
        if (!Double.isFinite(abilityRadius) || abilityRadius <= 0.0D) {
            throw new IllegalArgumentException("Ability radius must be positive and finite");
        }
        requirePositive(feastCooldown, "Feast cooldown");
        requirePositive(famineCooldown, "Famine cooldown");
        requirePositive(famineDuration, "Famine duration");
        requirePositive(cropProtection, "Crop protection");
        if (!Float.isFinite(feastSaturation) || feastSaturation < 0.0F
                || !Float.isFinite(foodSaturation) || foodSaturation < 0.0F) {
            throw new IllegalArgumentException("Saturation values must be finite and non-negative");
        }
        if (famineMinimumFood < 0 || famineMinimumFood > 20) {
            throw new IllegalArgumentException("Famine minimum food must be between 0 and 20");
        }
        if (!Double.isFinite(foodHealing) || foodHealing < 0.0D) {
            throw new IllegalArgumentException("Food healing must be finite and non-negative");
        }
        requireProbability(foodBonusChance, "Food bonus chance");
        requireProbability(usefulDropChance, "Useful drop chance");
        requireProbability(appleDropChance, "Apple drop chance");
        requireProbability(tallGrassDropChance, "Tall-grass drop chance");
    }

    public static FarmerSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new FarmerSettings(
                checked.decimal("abilities.radius-blocks", 13.0D, 1.0D, 128.0D),
                checked.seconds(
                        "feast.cooldown-seconds",
                        Duration.ofSeconds(30),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(30)),
                (float) checked.decimal("feast.saturation", 4.0D, 0.0D, 20.0D),
                checked.seconds(
                        "famine.cooldown-seconds",
                        Duration.ofSeconds(90),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(30)),
                checked.seconds(
                        "famine.duration-seconds",
                        Duration.ofSeconds(30),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.integer("famine.minimum-food-points", 5, 0, 20),
                checked.probability("food.bonus-chance", 0.30D),
                checked.decimal("food.healing", 2.0D, 0.0D, 2048.0D),
                (float) checked.decimal("food.saturation", 2.0D, 0.0D, 20.0D),
                checked.probability("harvest.useful-drop-chance", 0.01D),
                checked.probability("harvest.apple-drop-chance", 0.0025D),
                checked.probability("tall-grass.drop-chance", 0.10D),
                checked.seconds(
                        "harvest.teammate-protection-seconds",
                        Duration.ofSeconds(80),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)));
    }

    private static void requireProbability(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0D || value > 1.0D) {
            throw new IllegalArgumentException(name + " must be between 0 and 1");
        }
    }

    private static void requirePositive(Duration value, String name) {
        Duration checked = Objects.requireNonNull(value, "value");
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }
}
