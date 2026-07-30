package me.jadehypixel.annihilation.classes.impl.acrobat;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record AcrobatSettings(
        Duration jumpCooldown,
        double horizontalVelocity,
        double verticalVelocity,
        int minimumFoodLevel,
        float jumpSoundVolume,
        float jumpSoundPitch
) {
    public static AcrobatSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new AcrobatSettings(
                checked.seconds(
                        "double-jump.cooldown-seconds",
                        Duration.ofSeconds(8),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.decimal("double-jump.horizontal-velocity", 1.0D, 0.0D, 4.0D),
                checked.decimal("double-jump.vertical-velocity", 1.0D, 0.0D, 4.0D),
                checked.integer("minimum-food-level", 7, 0, 20),
                (float) checked.decimal(
                        "double-jump.sound-volume", 0.9D, 0.0D, 4.0D),
                (float) checked.decimal(
                        "double-jump.sound-pitch", 1.15D, 0.5D, 2.0D));
    }
}
