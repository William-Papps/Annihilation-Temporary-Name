package me.jadehypixel.annihilation.classes.impl.bard;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record BardSettings(
        double effectRadius,
        double intimidateAttackDamagePenalty,
        Duration friendlyEffectDuration,
        Duration hostileEffectDuration,
        Duration songCooldown,
        Duration switchCooldown,
        Duration ownerReplacementCooldown,
        Duration enemyReplacementCooldown,
        int effectPeriodTicks,
        int particlePeriodTicks
) {
    public BardSettings {
        if (!Double.isFinite(effectRadius) || effectRadius <= 0.0D) {
            throw new IllegalArgumentException("Effect radius must be positive and finite");
        }
        if (!Double.isFinite(intimidateAttackDamagePenalty)
                || intimidateAttackDamagePenalty < 0.0D) {
            throw new IllegalArgumentException(
                    "Intimidate attack damage penalty must be finite and non-negative");
        }
        requirePositive(friendlyEffectDuration, "Friendly effect duration");
        requirePositive(hostileEffectDuration, "Hostile effect duration");
        requirePositive(songCooldown, "Song cooldown");
        requirePositive(switchCooldown, "Switch cooldown");
        requirePositive(ownerReplacementCooldown, "Owner replacement cooldown");
        requirePositive(enemyReplacementCooldown, "Enemy replacement cooldown");
        if (effectPeriodTicks <= 0 || particlePeriodTicks <= 0) {
            throw new IllegalArgumentException("Bard task periods must be positive");
        }
    }

    public static BardSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new BardSettings(
                checked.decimal("effects.radius", 15.0D, 1.0D, 128.0D),
                checked.decimal(
                        "effects.intimidate-attack-damage-penalty",
                        1.5D,
                        0.0D,
                        100.0D),
                checked.seconds(
                        "effects.friendly-duration-seconds",
                        Duration.ofSeconds(20),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "effects.hostile-duration-seconds",
                        Duration.ofSeconds(10),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "cooldowns.song-seconds",
                        Duration.ofSeconds(30),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "cooldowns.switch-seconds",
                        Duration.ofSeconds(12),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "cooldowns.owner-replacement-seconds",
                        Duration.ofSeconds(10),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "cooldowns.enemy-replacement-seconds",
                        Duration.ofSeconds(30),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.integer("effects.period-ticks", 5, 1, 200),
                checked.integer("particles.period-ticks", 10, 1, 200));
    }

    Duration effectDuration(BardSong song) {
        return song.audience() == BardSong.Audience.ALLIES
                ? friendlyEffectDuration
                : hostileEffectDuration;
    }

    private static void requirePositive(Duration duration, String name) {
        Duration checked = Objects.requireNonNull(duration, "duration");
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }
}
