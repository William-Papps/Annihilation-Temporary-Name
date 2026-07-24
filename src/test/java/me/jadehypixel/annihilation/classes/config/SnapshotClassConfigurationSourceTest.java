package me.jadehypixel.annihilation.classes.config;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationFileSpec;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;
import me.jadehypixel.annihilation.config.ReloadCategory;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SnapshotClassConfigurationSourceTest {
    @Test
    void independentClassMechanicsOverrideLegacyValues() {
        ConfigurationDocument legacy = document("config.yml", Map.of(
                "classes", Map.of("scout", Map.of("grapple", Map.of("cooldown-seconds", 5.0D)))));
        ConfigurationDocument scout = document("classes/scout.yml", Map.of(
                "mechanics", Map.of("grapple", Map.of("cooldown-seconds", 0.2D))));
        SnapshotClassConfigurationSource source = new SnapshotClassConfigurationSource(new ConfigurationSnapshot(
                1L, Instant.EPOCH, Map.of("config.yml", legacy, "classes/scout.yml", scout)));

        assertEquals(0.2D, source.get("classes.scout.grapple.cooldown-seconds"));
        assertNull(source.get("gameplay.unrelated"));
    }

    @Test
    void legacyValueRemainsACompatibilityFallback() {
        ConfigurationDocument legacy = document("config.yml", Map.of(
                "classes", Map.of("civilian", Map.of("test-value", 7))));
        ConfigurationDocument civilian = document("classes/civilian.yml", Map.of("mechanics", Map.of()));
        SnapshotClassConfigurationSource source = new SnapshotClassConfigurationSource(new ConfigurationSnapshot(
                1L, Instant.EPOCH, Map.of("config.yml", legacy, "classes/civilian.yml", civilian)));

        assertEquals(7, source.get("classes.civilian.test-value"));
    }

    private static ConfigurationDocument document(String path, Map<String, Object> values) {
        return new ConfigurationDocument(
                new ConfigurationFileSpec(path, 1, ReloadCategory.NEXT_APPLICATION), values);
    }
}
