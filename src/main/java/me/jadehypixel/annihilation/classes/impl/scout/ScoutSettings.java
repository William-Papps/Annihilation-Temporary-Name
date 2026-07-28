package me.jadehypixel.annihilation.classes.impl.scout;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record ScoutSettings(
        int passiveSpeedLevel,
        Duration grappleCooldown,
        Duration combatTagDuration,
        double fallDamageMultiplier,
        double durabilityLossChance,
        ScoutPhysicsSettings physics
) {
    public static ScoutSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new ScoutSettings(
                checked.integer("passive.speed-level", 1, 0, 10),
                checked.seconds(
                        "grapple.cooldown-seconds",
                        Duration.ofMillis(200),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.seconds(
                        "grapple.combat-tag-seconds",
                        Duration.ofSeconds(5),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.decimal("grapple.fall-damage-multiplier", 0.5D, 0.0D, 1.0D),
                checked.probability("grapple.durability-loss-chance", 0.25D),
                ScoutPhysicsSettings.from(checked));
    }
}
