package me.jadehypixel.annihilation.classes.impl.assassin;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record AssassinSettings(
        Duration leapDuration,
        Duration leapCooldown,
        Duration killCooldownReduction,
        double horizontalVelocity,
        double baseVerticalVelocity,
        double upwardLookContribution
) {
    public static AssassinSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        AssassinSettings settings = new AssassinSettings(
                checked.seconds(
                        "leap.duration-seconds",
                        Duration.ofSeconds(6),
                        Duration.ofSeconds(1),
                        Duration.ofMinutes(1)),
                checked.seconds(
                        "leap.cooldown-seconds",
                        Duration.ofSeconds(24),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.seconds(
                        "leap.kill-reduction-seconds",
                        Duration.ofSeconds(8),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.decimal("leap.horizontal-velocity", 2.1D, 0.0D, 8.0D),
                checked.decimal("leap.base-vertical-velocity", 0.65D, 0.0D, 4.0D),
                checked.decimal("leap.upward-look-contribution", 1.1D, 0.0D, 4.0D));
        if (settings.leapCooldown.compareTo(settings.leapDuration) < 0) {
            throw new IllegalArgumentException("Assassin Leap cooldown cannot be shorter than its duration");
        }
        if (settings.killCooldownReduction.compareTo(settings.leapCooldown) > 0) {
            throw new IllegalArgumentException(
                    "Assassin kill cooldown reduction cannot exceed the Leap cooldown");
        }
        return settings;
    }
}
