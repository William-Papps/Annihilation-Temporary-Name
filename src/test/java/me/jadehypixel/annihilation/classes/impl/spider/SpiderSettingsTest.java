package me.jadehypixel.annihilation.classes.impl.spider;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SpiderSettingsTest {
    @Test
    void defaultsSeparatePublishedValuesFromConfigurableGeometryFallbacks() {
        SpiderSettings settings = SpiderSettings.from(
                new ClassConfig(OfficialClassIds.SPIDER, ignored -> null));

        assertEquals(Duration.ofSeconds(10), settings.vineLifetime());
        assertEquals(5, settings.vineScanPeriodTicks());
        assertEquals(1, settings.vineHorizontalRadius());
        assertEquals(2, settings.vineVerticalAbove());
        assertEquals(Duration.ofSeconds(20), settings.webLifetime());
        assertEquals(4, settings.activeWebLimit());
        assertEquals(2, settings.behindDistance());
        assertEquals(1, settings.pyramidRadius());
        assertEquals(2.0D, settings.landingHealth());
        assertEquals(Duration.ofSeconds(10), settings.absorptionDuration());
        assertEquals(Duration.ofSeconds(20), settings.regenerationDuration());
        assertEquals(0, settings.landingEffectAmplifier());
    }

    @Test
    void acceptsValidatedOverrides() {
        SpiderSettings settings = SpiderSettings.from(new ClassConfig(
                OfficialClassIds.SPIDER,
                path -> path.endsWith("web.active-limit") ? 6 : null));

        assertEquals(6, settings.activeWebLimit());
    }
}
