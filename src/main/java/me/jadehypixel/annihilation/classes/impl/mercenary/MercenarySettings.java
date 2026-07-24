package me.jadehypixel.annihilation.classes.impl.mercenary;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record MercenarySettings(
        int rangeBlocks,
        Duration markDuration,
        Duration targetImmunity,
        Duration userCooldown,
        double finalDamageMultiplier
) {
    public static MercenarySettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new MercenarySettings(
                checked.integer("mark.range-blocks", 20, 1, 200),
                checked.seconds(
                        "mark.duration-seconds",
                        Duration.ofSeconds(10),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "mark.target-immunity-seconds",
                        Duration.ofSeconds(10),
                        Duration.ZERO,
                        Duration.ofMinutes(30)),
                checked.seconds(
                        "mark.user-cooldown-seconds",
                        Duration.ofSeconds(20),
                        Duration.ZERO,
                        Duration.ofMinutes(30)),
                checked.decimal("mark.final-damage-multiplier", 1.3D, 1.0D, 10.0D));
    }

    Duration targetLockDuration() {
        return markDuration.plus(targetImmunity);
    }
}
