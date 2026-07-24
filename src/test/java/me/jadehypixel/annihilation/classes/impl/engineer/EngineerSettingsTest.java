package me.jadehypixel.annihilation.classes.impl.engineer;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EngineerSettingsTest {
    @Test
    void defaultsFollowTheNewestIndexedWikiTable() {
        EngineerSettings settings = EngineerSettings.from(
                new ClassConfig(OfficialClassIds.ENGINEER, ignored -> null));

        assertEquals(Duration.ofSeconds(30), settings.chargeCooldown());
        assertEquals(2.2D, settings.dynamiteRadius());
        assertEquals(Duration.ofMillis(950), settings.dynamiteFuse());
        assertEquals(3.5D, settings.c4Radius());
        assertEquals(Duration.ofSeconds(6), settings.c4Fuse());
        assertEquals(10.0D, settings.nukeRadius());
        assertEquals(Duration.ofSeconds(10), settings.nukeFuse());
        assertEquals(6.0D, settings.playerExplosionDamage());
        assertEquals(5.0D, settings.martyrdomRadius());
        assertEquals(2.0D, settings.martyrdomDamage());
    }

    @Test
    void acceptsValidatedFractionalOverrides() {
        EngineerSettings settings = EngineerSettings.from(new ClassConfig(
                OfficialClassIds.ENGINEER,
                path -> switch (path) {
                    case "classes.engineer.bunker-buster.cooldown-seconds" -> 28.5D;
                    case "classes.engineer.bunker-buster.throw-velocity" -> 0.9D;
                    case "classes.engineer.bunker-buster.fuse-particle-period-ticks" -> 4;
                    case "classes.engineer.bunker-buster.player-damage" -> 5.5D;
                    case "classes.engineer.bunker-buster.dynamite.radius-blocks" -> 2.5D;
                    case "classes.engineer.bunker-buster.dynamite.fuse-seconds" -> 1.25D;
                    case "classes.engineer.bunker-buster.c4.radius-blocks" -> 4.0D;
                    case "classes.engineer.bunker-buster.c4.fuse-seconds" -> 5.5D;
                    case "classes.engineer.bunker-buster.nuke.radius-blocks" -> 11.0D;
                    case "classes.engineer.bunker-buster.nuke.fuse-seconds" -> 9.5D;
                    case "classes.engineer.martyrdom.radius-blocks" -> 6.0D;
                    case "classes.engineer.martyrdom.damage" -> 3.0D;
                    default -> null;
                }));

        assertEquals(Duration.ofMillis(28_500), settings.chargeCooldown());
        assertEquals(0.9D, settings.throwVelocity());
        assertEquals(4L, settings.fuseParticlePeriodTicks());
        assertEquals(Duration.ofMillis(1_250), settings.dynamiteFuse());
        assertEquals(Duration.ofMillis(5_500), settings.c4Fuse());
        assertEquals(Duration.ofMillis(9_500), settings.nukeFuse());
        assertEquals(3.0D, settings.martyrdomDamage());
    }
}
