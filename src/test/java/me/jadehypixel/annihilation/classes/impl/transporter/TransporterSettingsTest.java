package me.jadehypixel.annihilation.classes.impl.transporter;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TransporterSettingsTest {
    @Test
    void defaultsUseTheConfiguredFastTravelOverride() {
        TransporterSettings settings = TransporterSettings.from(new ClassConfig(
                OfficialClassIds.TRANSPORTER, ignored -> null));

        assertEquals(Duration.ofMillis(400), settings.travelCooldown());
        assertEquals(1, settings.experiencePerUse());
        assertEquals(10, settings.particlePeriodTicks());
        assertEquals(32, settings.maximumPortalNameLength());
    }

    @Test
    void validatesConfigurationBounds() {
        assertThrows(IllegalArgumentException.class, () -> TransporterSettings.from(
                new ClassConfig(OfficialClassIds.TRANSPORTER,
                        path -> path.endsWith("travel.cooldown-seconds") ? 0 : null)));
        assertThrows(IllegalArgumentException.class, () -> TransporterSettings.from(
                new ClassConfig(OfficialClassIds.TRANSPORTER,
                        path -> path.endsWith("naming.maximum-length") ? 0 : null)));
    }
}
