package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;

import java.time.Duration;
import java.util.Objects;

/** Typed balance settings for boss-shop and Legendary abilities. */
public record BossItemSettings(
        double venomChance,
        Duration venomDuration,
        Duration aetherDuration,
        Duration aetherCooldown,
        double graceBlocksPerDurability,
        boolean extinguishmentIncludesLava,
        Duration earthShakerCooldown,
        double earthShakerRadius,
        double earthShakerInnerRadius,
        double earthShakerOuterDamageHearts,
        double earthShakerInnerDamageHearts,
        Duration winterMaximumDuration,
        Duration winterMinimumCooldown,
        Duration winterMaximumCooldown,
        double stomperUpwardVelocity
) {
    public BossItemSettings {
        probability(venomChance, "venomChance");
        positive(venomDuration, "venomDuration");
        positive(aetherDuration, "aetherDuration");
        positive(aetherCooldown, "aetherCooldown");
        positive(graceBlocksPerDurability, "graceBlocksPerDurability");
        positive(earthShakerCooldown, "earthShakerCooldown");
        positive(earthShakerRadius, "earthShakerRadius");
        positive(earthShakerInnerRadius, "earthShakerInnerRadius");
        positive(earthShakerOuterDamageHearts, "earthShakerOuterDamageHearts");
        positive(earthShakerInnerDamageHearts, "earthShakerInnerDamageHearts");
        positive(winterMaximumDuration, "winterMaximumDuration");
        positive(winterMinimumCooldown, "winterMinimumCooldown");
        positive(winterMaximumCooldown, "winterMaximumCooldown");
        positive(stomperUpwardVelocity, "stomperUpwardVelocity");
        if (earthShakerInnerRadius > earthShakerRadius) {
            throw new IllegalArgumentException("Earth Shaker inner radius exceeds radius");
        }
    }

    public static BossItemSettings from(ConfigurationSnapshot snapshot) {
        ConfigurationDocument file = Objects.requireNonNull(snapshot, "snapshot")
                .require("gameplay.yml");
        return new BossItemSettings(
                file.decimal("boss-items.boss-shop.sword-of-venom.proc-chance"),
                seconds(file, "boss-items.boss-shop.sword-of-venom.poison-seconds"),
                seconds(file, "boss-items.boss-shop.bow-of-aether.levitation-seconds"),
                seconds(file, "boss-items.boss-shop.bow-of-aether.cooldown-seconds"),
                file.decimal("boss-items.boss-shop.boots-of-grace.blocks-per-durability"),
                file.bool("boss-items.boss-shop.helmet-of-extinguishment.include-lava"),
                seconds(file, "boss-items.legendary.earth-shaker.cooldown-seconds"),
                file.decimal("boss-items.legendary.earth-shaker.radius"),
                file.decimal("boss-items.legendary.earth-shaker.inner-radius"),
                file.decimal("boss-items.legendary.earth-shaker.outer-damage-hearts"),
                file.decimal("boss-items.legendary.earth-shaker.inner-damage-hearts"),
                seconds(file, "boss-items.legendary.winters-wrath.maximum-duration-seconds"),
                seconds(file, "boss-items.legendary.winters-wrath.minimum-cooldown-seconds"),
                seconds(file, "boss-items.legendary.winters-wrath.maximum-cooldown-seconds"),
                file.decimal("boss-items.legendary.stomper.upward-velocity"));
    }

    private static Duration seconds(ConfigurationDocument file, String path) {
        return Duration.ofMillis(Math.round(file.decimal(path) * 1_000.0D));
    }

    private static void probability(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0D || value > 1.0D) {
            throw new IllegalArgumentException(name + " must be 0-1");
        }
    }

    private static void positive(double value, String name) {
        if (!Double.isFinite(value) || value <= 0.0D) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static void positive(Duration value, String name) {
        if (Objects.requireNonNull(value, name).isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }
}
