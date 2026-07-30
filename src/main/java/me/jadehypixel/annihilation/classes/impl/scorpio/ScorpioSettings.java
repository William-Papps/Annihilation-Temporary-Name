package me.jadehypixel.annihilation.classes.impl.scorpio;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record ScorpioSettings(
        Duration hookLifetime,
        Duration hookCooldown,
        double projectileSpeedMultiplier,
        Duration enemyTeleportDelay,
        double enemyLandingDistance,
        Duration enemyFallImmunity,
        double allyLaunchSpeed,
        Duration allyFallImmunity,
        int successfulHooksBeforeWeakness,
        int weaknessLevel,
        Duration weaknessDuration
) {
    public static ScorpioSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new ScorpioSettings(
                checked.seconds(
                        "hook.lifetime-seconds",
                        Duration.ofSeconds(3),
                        Duration.ofMillis(50),
                        Duration.ofSeconds(30)),
                checked.seconds(
                        "hook.cooldown-seconds",
                        Duration.ofSeconds(3),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.decimal(
                        "projectile-speed-multiplier",
                        0.5D,
                        0.01D,
                        2.0D),
                checked.seconds(
                        "enemy.teleport-delay-seconds",
                        Duration.ofMillis(300),
                        Duration.ZERO,
                        Duration.ofSeconds(5)),
                checked.decimal(
                        "enemy.landing-distance-blocks",
                        0.5D,
                        0.0D,
                        5.0D),
                checked.seconds(
                        "enemy.fall-immunity-seconds",
                        Duration.ofSeconds(10),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.decimal(
                        "ally.horizontal-launch-speed",
                        1.5D,
                        0.0D,
                        5.0D),
                checked.seconds(
                        "ally.fall-immunity-seconds",
                        Duration.ofSeconds(5),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.integer(
                        "passive.successes-before-weakness",
                        3,
                        1,
                        100),
                checked.integer(
                        "passive.weakness-level",
                        1,
                        1,
                        10),
                checked.seconds(
                        "passive.weakness-seconds",
                        Duration.ofSeconds(2),
                        Duration.ZERO,
                        Duration.ofMinutes(5)));
    }
}
