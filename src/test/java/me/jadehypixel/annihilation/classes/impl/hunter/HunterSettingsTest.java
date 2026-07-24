package me.jadehypixel.annihilation.classes.impl.hunter;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HunterSettingsTest {
    @Test
    void defaultsRetainPublishedValuesAndIsolateUnpublishedForces() {
        HunterSettings settings = HunterSettings.from(
                new ClassConfig(OfficialClassIds.HUNTER, ignored -> null));

        assertEquals(Duration.ofSeconds(40), settings.trapCooldown());
        assertEquals(1, settings.trapFootprintRadius());
        assertEquals(2, settings.freezeSlownessLevel());
        assertEquals(Duration.ofSeconds(10), settings.freezeDuration());
        assertEquals(4.0D, settings.blastDamage());
        assertEquals(2, settings.decayWitherLevel());
        assertEquals(Duration.ofSeconds(8), settings.decayDuration());
        assertEquals(1, settings.levitationLevel());
        assertEquals(Duration.ofSeconds(50), settings.flurryCooldown());
        assertEquals(10.0D, settings.flurryRadius());
        assertEquals(12.0D, settings.flurryDamage());
        assertEquals(Duration.ofSeconds(20), settings.flurryLifetime());
        assertEquals(Duration.ofSeconds(5), settings.flurryCooldownReductionPerHit());
        assertEquals(Duration.ofSeconds(5), settings.flurryGlowDuration());
    }

    @Test
    void acceptsValidatedOverridesIncludingFractionalSeconds() {
        HunterSettings settings = HunterSettings.from(new ClassConfig(
                OfficialClassIds.HUNTER,
                path -> switch (path) {
                    case "classes.hunter.traps.cooldown-seconds" -> 35.5D;
                    case "classes.hunter.traps.footprint-radius" -> 2;
                    case "classes.hunter.traps.particle-period-ticks" -> 6;
                    case "classes.hunter.traps.freeze.slowness-level" -> 3;
                    case "classes.hunter.traps.freeze.duration-seconds" -> 9.5D;
                    case "classes.hunter.traps.blast.damage" -> 5.0D;
                    case "classes.hunter.traps.blast.horizontal-knockback" -> 1.8D;
                    case "classes.hunter.traps.blast.vertical-knockback" -> 0.7D;
                    case "classes.hunter.traps.decay.wither-level" -> 3;
                    case "classes.hunter.traps.decay.duration-seconds" -> 7.5D;
                    case "classes.hunter.traps.levitation.levitation-level" -> 2;
                    case "classes.hunter.traps.levitation.slowness-level" -> 2;
                    case "classes.hunter.traps.levitation.duration-seconds" -> 7.0D;
                    case "classes.hunter.flurry.cooldown-seconds" -> 45.5D;
                    case "classes.hunter.flurry.radius-blocks" -> 12.0D;
                    case "classes.hunter.flurry.damage" -> 10.0D;
                    case "classes.hunter.flurry.lifetime-seconds" -> 18.5D;
                    case "classes.hunter.flurry.cooldown-reduction-per-hit-seconds" -> 4.5D;
                    case "classes.hunter.flurry.glow-seconds" -> 6.5D;
                    case "classes.hunter.flurry.horizontal-knockback" -> 0.9D;
                    case "classes.hunter.flurry.vertical-knockback" -> 0.3D;
                    default -> null;
                }));

        assertEquals(Duration.ofMillis(35_500), settings.trapCooldown());
        assertEquals(2, settings.trapFootprintRadius());
        assertEquals(Duration.ofMillis(9_500), settings.freezeDuration());
        assertEquals(1.8D, settings.blastHorizontalKnockback());
        assertEquals(Duration.ofMillis(45_500), settings.flurryCooldown());
        assertEquals(Duration.ofMillis(18_500), settings.flurryLifetime());
        assertEquals(Duration.ofMillis(6_500), settings.flurryGlowDuration());
        assertEquals(0.3D, settings.flurryVerticalKnockback());
    }
}
