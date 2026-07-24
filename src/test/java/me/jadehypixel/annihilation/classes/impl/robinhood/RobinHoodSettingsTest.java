package me.jadehypixel.annihilation.classes.impl.robinhood;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RobinHoodSettingsTest {
    @Test
    void defaultsMatchPublishedValuesAndIsolateApproximateHorseAttributes() {
        RobinHoodSettings settings = RobinHoodSettings.from(
                new ClassConfig(OfficialClassIds.ROBIN_HOOD, ignored -> null));

        assertEquals(20.0D, settings.steedMaximumHealth());
        assertEquals(0.20D, settings.steedMovementSpeed());
        assertEquals(0.8D, settings.steedJumpStrength());
        assertEquals(Duration.ZERO, settings.minimumSteedLifetime());
        assertEquals(Duration.ofSeconds(2), settings.remountDelay());
        assertEquals(Duration.ofSeconds(80), settings.steedDeathCooldown());
        assertEquals(Duration.ofSeconds(10), settings.aerialAgilityDuration());
        assertEquals(Duration.ofSeconds(30), settings.aerialAgilityCooldown());
    }

    @Test
    void acceptsValidatedOverrides() {
        RobinHoodSettings settings = RobinHoodSettings.from(new ClassConfig(
                OfficialClassIds.ROBIN_HOOD,
                path -> switch (path.substring(path.lastIndexOf('.') + 1)) {
                    case "maximum-health" -> 40.0D;
                    case "movement-speed" -> 0.25D;
                    case "jump-strength" -> 0.7D;
                    case "minimum-active-seconds" -> 4;
                    case "remount-delay-seconds" -> 3;
                    case "death-cooldown-seconds" -> 60;
                    case "duration-seconds" -> 8;
                    case "cooldown-seconds" -> 20;
                    default -> null;
                }));

        assertEquals(40.0D, settings.steedMaximumHealth());
        assertEquals(0.25D, settings.steedMovementSpeed());
        assertEquals(0.7D, settings.steedJumpStrength());
        assertEquals(Duration.ofSeconds(4), settings.minimumSteedLifetime());
        assertEquals(Duration.ofSeconds(3), settings.remountDelay());
        assertEquals(Duration.ofSeconds(60), settings.steedDeathCooldown());
        assertEquals(Duration.ofSeconds(8), settings.aerialAgilityDuration());
        assertEquals(Duration.ofSeconds(20), settings.aerialAgilityCooldown());
    }
}
