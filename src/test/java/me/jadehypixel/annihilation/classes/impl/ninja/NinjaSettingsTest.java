package me.jadehypixel.annihilation.classes.impl.ninja;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NinjaSettingsTest {
    @Test
    void defaultsSeparateOfficialValuesFromProvisionalPresentationValues() {
        NinjaSettings settings = NinjaSettings.from(
                new ClassConfig(OfficialClassIds.NINJA, ignored -> null));

        assertEquals(Duration.ofSeconds(40), settings.smokeCooldown());
        assertEquals(Duration.ofSeconds(2), settings.smokeFuse());
        assertEquals(Duration.ofSeconds(4), settings.smokeFieldDuration());
        assertEquals(7.0D, settings.smokeRadius());
        assertEquals(2, settings.smokeEnemyEffectLevel());
        assertEquals(Duration.ofSeconds(4), settings.smokeEnemyEffectDuration());
        assertEquals(2, settings.smokeSpeedLevel());
        assertEquals(Duration.ofSeconds(2), settings.smokeSpeedLinger());
        assertEquals(Duration.ofSeconds(2), settings.shurikenCooldown());
        assertEquals(Duration.ofSeconds(15), settings.shurikenReturnDelay());
        assertEquals(Duration.ofSeconds(10), settings.shurikenProjectileLifetime());
        assertEquals(3, settings.shurikenProjectilesPerVolley());
        assertEquals(1.0D, settings.shurikenDamage());
        assertEquals(Duration.ofSeconds(3), settings.magicSlownessDuration());
        assertEquals(Duration.ofSeconds(2), settings.magicPoisonDuration());
        assertEquals(Duration.ofSeconds(5), settings.ascensionToggleLock());
        assertEquals(2, settings.ascensionJumpLevel());
    }

    @Test
    void acceptsValidatedOverridesIncludingFractionalSeconds() {
        NinjaSettings settings = NinjaSettings.from(new ClassConfig(
                OfficialClassIds.NINJA,
                path -> switch (path.substring(path.lastIndexOf('.') + 1)) {
                    case "cooldown-seconds" -> path.contains("smoke") ? 35.5D : 1.5D;
                    case "fuse-seconds" -> 1.25D;
                    case "field-duration-seconds" -> 6.0D;
                    case "radius-blocks" -> 8.0D;
                    case "enemy-effect-level" -> 1;
                    case "enemy-effect-duration-seconds" -> 5.0D;
                    case "speed-level" -> 3;
                    case "speed-linger-seconds" -> 2.5D;
                    case "return-delay-seconds" -> 12.0D;
                    case "projectile-lifetime-seconds" -> 8.5D;
                    case "projectiles-per-volley" -> 5;
                    case "damage" -> 2.0D;
                    case "velocity" -> 2.2D;
                    case "spread-degrees" -> 8.0D;
                    case "physical-knockback" -> 0.8D;
                    case "magic-knockback" -> 0.2D;
                    case "vertical-knockback" -> 0.25D;
                    case "magic-slowness-seconds" -> 4.0D;
                    case "magic-poison-seconds" -> 3.0D;
                    case "toggle-lock-seconds" -> 0.0D;
                    case "jump-boost-level" -> 3;
                    default -> null;
                }));

        assertEquals(Duration.ofMillis(35_500), settings.smokeCooldown());
        assertEquals(Duration.ofMillis(1_250), settings.smokeFuse());
        assertEquals(Duration.ofSeconds(6), settings.smokeFieldDuration());
        assertEquals(8.0D, settings.smokeRadius());
        assertEquals(Duration.ofMillis(1_500), settings.shurikenCooldown());
        assertEquals(Duration.ofMillis(8_500), settings.shurikenProjectileLifetime());
        assertEquals(5, settings.shurikenProjectilesPerVolley());
        assertEquals(2.0D, settings.shurikenDamage());
        assertEquals(2.2D, settings.shurikenVelocity());
        assertEquals(Duration.ZERO, settings.ascensionToggleLock());
        assertEquals(3, settings.ascensionJumpLevel());
    }
}
