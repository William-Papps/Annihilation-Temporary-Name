package me.jadehypixel.annihilation.classes.impl.spy;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SpySettingsTest {
    @Test
    void defaultsKeepPublishedTimingsSeparateFromProvisionalGeometry() {
        SpySettings settings = SpySettings.from(
                new ClassConfig(OfficialClassIds.SPY, ignored -> null));

        assertEquals(Duration.ofSeconds(2), settings.vanishCharge());
        assertEquals(3.0D, settings.vanishMovementRadius());
        assertEquals(1.0D, settings.backstabBonusDamage());
        assertEquals(60.0D, settings.backstabMaximumRearAngleDegrees());
        assertEquals(Duration.ofSeconds(6), settings.fleeDuration());
        assertEquals(Duration.ofSeconds(40), settings.fleeCooldown());
        assertEquals(20.0D, settings.fleeEnemyNexusRadius());
        assertEquals(16.0D, settings.cloneTargetRange());
        assertEquals(0.15D, settings.cloneMovementPerTick());
        assertEquals(2.5D, settings.clonePunchRange());
        assertEquals(20L, settings.clonePulseTicks());
    }

    @Test
    void acceptsFractionalValidatedOverrides() {
        SpySettings settings = SpySettings.from(new ClassConfig(
                OfficialClassIds.SPY,
                path -> switch (path) {
                    case "classes.spy.vanish.charge-seconds" -> 1.5D;
                    case "classes.spy.vanish.movement-radius-blocks" -> 2.5D;
                    case "classes.spy.backstab.maximum-rear-angle-degrees" -> 45.0D;
                    case "classes.spy.flee.duration-seconds" -> 7.5D;
                    case "classes.spy.flee.cooldown-seconds" -> 35.5D;
                    case "classes.spy.flee.clone-pulse-ticks" -> 4;
                    default -> null;
                }));

        assertEquals(Duration.ofMillis(1_500), settings.vanishCharge());
        assertEquals(2.5D, settings.vanishMovementRadius());
        assertEquals(45.0D, settings.backstabMaximumRearAngleDegrees());
        assertEquals(Duration.ofMillis(7_500), settings.fleeDuration());
        assertEquals(Duration.ofMillis(35_500), settings.fleeCooldown());
        assertEquals(4L, settings.clonePulseTicks());
    }
}
