package me.jadehypixel.annihilation.classes.impl.builder;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BuilderSettingsTest {
    @Test
    void defaultsMatchCurrentPublishedValues() {
        BuilderSettings settings = BuilderSettings.from(new ClassConfig(
                OfficialClassIds.BUILDER, ignored -> null));

        assertEquals(Duration.ofSeconds(90), settings.resourceDropCooldown());
        for (BuilderResource resource : BuilderResource.values()) {
            assertEquals(resource.officialMaximum(), settings.maximum(resource));
        }
        assertEquals(0.30D, settings.delayingBlockChance());
        assertEquals(Duration.ofMillis(1_500), settings.placementExperienceCooldown());
        assertEquals(2, settings.placementExperience());
        assertEquals(10, settings.cacheProductionAmount());
        assertEquals(60, settings.cacheProductionPeriodTicks());
        assertEquals(960, settings.cacheCapacity());
        assertEquals(Duration.ofSeconds(45), settings.cacheBreakCooldown());
        assertEquals(Duration.ofSeconds(60), settings.stashDuration());
        assertEquals(5.0D, settings.delayingRadius());
        assertEquals(Duration.ofSeconds(8), settings.delayingDuration());
        assertEquals(1, settings.delayingAmplifier());
        assertEquals(0, settings.engineerDelayingAmplifier());
        assertEquals(8.0D, settings.friendlyPlacementDistance());
        assertEquals(3.0D, settings.enemyPlacementDistance());
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> BuilderSettings.from(
                configured("resource-drop.cooldown-seconds", 0)));
        assertThrows(IllegalArgumentException.class, () -> BuilderSettings.from(
                configured("resource-drop.delaying-block-chance", 1.1D)));
        assertThrows(IllegalArgumentException.class, () -> BuilderSettings.from(
                configured("cache.capacity", 0)));
        assertThrows(IllegalArgumentException.class, () -> BuilderSettings.from(
                configured("delaying-block.radius-blocks", 0)));
    }

    private static ClassConfig configured(String suffix, Object value) {
        return new ClassConfig(
                OfficialClassIds.BUILDER,
                path -> path.endsWith(suffix) ? value : null);
    }
}
