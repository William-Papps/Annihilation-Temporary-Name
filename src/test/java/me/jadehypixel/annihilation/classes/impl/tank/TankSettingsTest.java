package me.jadehypixel.annihilation.classes.impl.tank;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TankSettingsTest {
    @Test
    void defaultsSeparatePublishedAndUnpublishedValues() {
        TankSettings settings = TankSettings.from(
                new ClassConfig(OfficialClassIds.TANK, ignored -> null));

        assertEquals(30.0D, settings.maximumStamina());
        assertEquals(1.0D, settings.damageToStaminaScale());
        assertEquals(1.0D, settings.minimumStaminaDrain());
        assertEquals(1.0D, settings.staminaRecoveryPerSecond());
        assertEquals(5.0D, settings.phalanxRadius());
        assertEquals(Duration.ofSeconds(5), settings.devastatingEdgeCharge());
        assertEquals(Duration.ofSeconds(5), settings.devastatingEdgeWindow());
        assertEquals(2.0D, settings.devastatingEdgeMultiplier());
        assertEquals(Duration.ofSeconds(60), settings.shieldChargeCooldown());
        assertEquals(9.0D, settings.shieldChargeDistance());
        assertEquals(4.0D, settings.shieldChargeDamage());
        assertEquals(Duration.ofSeconds(5), settings.shieldChargeConfusionDuration());
    }

    @Test
    void acceptsValidatedOverrides() {
        TankSettings settings = TankSettings.from(new ClassConfig(
                OfficialClassIds.TANK,
                path -> {
                    if (path.endsWith("maximum-stamina")) {
                        return 40.0D;
                    }
                    if (path.endsWith("damage-to-stamina-scale")) {
                        return 2.0D;
                    }
                    if (path.endsWith("minimum-drain-per-hit")) {
                        return 2.0D;
                    }
                    if (path.endsWith("recovery-per-second")) {
                        return 4.0D;
                    }
                    if (path.endsWith("phalanx-radius-blocks")) {
                        return 6.0D;
                    }
                    if (path.endsWith("devastating-edge.charge-seconds")) {
                        return 4;
                    }
                    if (path.endsWith("hit-window-seconds")) {
                        return 6;
                    }
                    if (path.endsWith("damage-multiplier")) {
                        return 2.5D;
                    }
                    if (path.endsWith("cooldown-seconds")) {
                        return 50;
                    }
                    if (path.endsWith("distance-blocks")) {
                        return 10.0D;
                    }
                    if (path.endsWith("velocity")) {
                        return 1.2D;
                    }
                    if (path.endsWith("maximum-ticks")) {
                        return 18;
                    }
                    if (path.endsWith("hit-radius-blocks")) {
                        return 2.0D;
                    }
                    if (path.endsWith("shield-charge.damage")) {
                        return 5.0D;
                    }
                    if (path.endsWith("confusion-seconds")) {
                        return 7;
                    }
                    if (path.endsWith("confusion-level")) {
                        return 2;
                    }
                    if (path.endsWith("knockback")
                            && !path.endsWith("vertical-knockback")) {
                        return 1.5D;
                    }
                    if (path.endsWith("vertical-knockback")) {
                        return 0.5D;
                    }
                    return null;
                }));

        assertEquals(40.0D, settings.maximumStamina());
        assertEquals(2.0D, settings.damageToStaminaScale());
        assertEquals(2.0D, settings.minimumStaminaDrain());
        assertEquals(4.0D, settings.staminaRecoveryPerSecond());
        assertEquals(6.0D, settings.phalanxRadius());
        assertEquals(Duration.ofSeconds(4), settings.devastatingEdgeCharge());
        assertEquals(Duration.ofSeconds(6), settings.devastatingEdgeWindow());
        assertEquals(2.5D, settings.devastatingEdgeMultiplier());
        assertEquals(Duration.ofSeconds(50), settings.shieldChargeCooldown());
        assertEquals(10.0D, settings.shieldChargeDistance());
        assertEquals(1.2D, settings.shieldChargeVelocity());
        assertEquals(18, settings.shieldChargeMaximumTicks());
        assertEquals(2.0D, settings.shieldChargeHitRadius());
        assertEquals(5.0D, settings.shieldChargeDamage());
        assertEquals(Duration.ofSeconds(7), settings.shieldChargeConfusionDuration());
        assertEquals(1, settings.shieldChargeConfusionAmplifier());
        assertEquals(1.5D, settings.shieldChargeKnockback());
        assertEquals(0.5D, settings.shieldChargeVerticalKnockback());
    }
}
