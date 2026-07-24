package me.jadehypixel.annihilation.classes.impl.miner;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record MinerSettings(
        double passiveDoubleChance,
        Duration goldRushDuration,
        Duration goldRushCooldown,
        double goldRushTripleChance,
        double goldRushCoalChance,
        int blastFurnaceInterval
) {
    public static MinerSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        Duration duration = checked.seconds(
                "gold-rush.duration-seconds",
                Duration.ofSeconds(10),
                Duration.ZERO,
                Duration.ofMinutes(10));
        Duration cooldown = checked.seconds(
                "gold-rush.cooldown-seconds",
                Duration.ofSeconds(60),
                Duration.ZERO,
                Duration.ofMinutes(30));
        if (cooldown.compareTo(duration) < 0) {
            throw new IllegalArgumentException(
                    "classes.miner.gold-rush.cooldown-seconds cannot be shorter than the effect duration");
        }
        return new MinerSettings(
                checked.probability("passive-double-chance", 0.67D),
                duration,
                cooldown,
                checked.probability("gold-rush.triple-chance", 0.67D),
                checked.probability("gold-rush.bonus-coal-chance", 0.20D),
                checked.integer("blast-furnace.resource-interval", 16, 1, 10_000));
    }
}
