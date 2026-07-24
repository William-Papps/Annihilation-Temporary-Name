package me.jadehypixel.annihilation.classes.impl.riftwalker;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RiftWalkerSettingsTest {
    @Test
    void defaultsKeepPublishedTimingsSeparateFromProvisionalGeometry() {
        RiftWalkerSettings settings = RiftWalkerSettings.from(
                new ClassConfig(OfficialClassIds.RIFT_WALKER, ignored -> null));

        assertEquals(Duration.ofSeconds(10), settings.channelDuration());
        assertEquals(3.0D, settings.riftRadius());
        assertEquals(4, settings.maximumTravelers());
        assertEquals(Duration.ofSeconds(5), settings.weaknessDuration());
        assertEquals(1, settings.weaknessAmplifier());
        assertEquals(Duration.ofSeconds(30), settings.cooldownPerTraveler());
        assertEquals(16.0D, settings.nexusExclusionRadius());
        assertEquals(32.0D, settings.enemyLandDistance());
    }

    @Test
    void acceptsValidatedCooldownOverride() {
        RiftWalkerSettings settings = RiftWalkerSettings.from(new ClassConfig(
                OfficialClassIds.RIFT_WALKER,
                path -> path.endsWith("cooldown-per-traveler-seconds") ? 20 : null));

        assertEquals(Duration.ofSeconds(20), settings.cooldownPerTraveler());
    }
}
