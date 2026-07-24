package me.jadehypixel.annihilation.classes.impl.pyro;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record PyroSettings(
        double meleeIgniteChance,
        Duration meleeBurnDuration,
        Duration arrowBurnDuration,
        double firestormRadius,
        Duration firestormEnemyBurnDuration,
        double firestormBurningBonusDamage,
        Duration firestormAllyResistanceDuration,
        Duration firestormCooldown
) {
    public static PyroSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new PyroSettings(
                checked.probability("melee.ignite-chance", 0.25D),
                checked.seconds(
                        "melee.burn-seconds",
                        Duration.ofSeconds(3),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "bow.burn-seconds",
                        Duration.ofSeconds(20),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                checked.decimal("firestorm.radius", 5.0D, 0.0D, 100.0D),
                checked.seconds(
                        "firestorm.enemy-burn-seconds",
                        Duration.ofSeconds(6),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                checked.decimal("firestorm.burning-bonus-damage", 4.0D, 0.0D, 1_000.0D),
                checked.seconds(
                        "firestorm.ally-fire-resistance-seconds",
                        Duration.ofSeconds(10),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "firestorm.cooldown-seconds",
                        Duration.ofSeconds(40),
                        Duration.ZERO,
                        Duration.ofMinutes(30)));
    }
}
