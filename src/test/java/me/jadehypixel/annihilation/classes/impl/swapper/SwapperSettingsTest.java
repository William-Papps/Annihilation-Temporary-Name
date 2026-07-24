package me.jadehypixel.annihilation.classes.impl.swapper;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SwapperSettingsTest {
    @Test
    void canonicalDefaultsMatchTheCurrentWikiRevision() {
        SwapperSettings settings = SwapperSettings.from(
                new ClassConfig(OfficialClassIds.SWAPPER, ignored -> null));

        assertEquals(20, settings.targetRangeBlocks());
        assertEquals(Duration.ofSeconds(5), settings.absorptionDuration());
        assertEquals(Duration.ofSeconds(3), settings.targetSlownessDuration());
        assertEquals(Duration.ofSeconds(10), settings.targetFallImmunity());
        assertEquals(Duration.ofSeconds(3), settings.targetSwapImmunity());
        assertEquals(Duration.ofSeconds(20), settings.abilityCooldown());
    }

    @Test
    void acceptsValidatedConfigurationOverrides() {
        SwapperSettings settings = SwapperSettings.from(new ClassConfig(
                OfficialClassIds.SWAPPER,
                path -> path.endsWith("target.range-blocks") ? 12 : null));

        assertEquals(12, settings.targetRangeBlocks());
    }
}
