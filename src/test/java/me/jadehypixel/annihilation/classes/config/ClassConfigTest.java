package me.jadehypixel.annihilation.classes.config;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassConfigTest {
    @Test
    void readsOnlyTheRequestedClassSectionWithTypedValues() {
        Map<String, Object> values = Map.of(
                "classes.miner.double-chance", 0.67D,
                "classes.miner.active-seconds", 10,
                "classes.miner.enabled", true,
                "classes.miner.item-name", " Gold Rush "
        );
        ClassConfig config = new ClassConfigService(values::get).forClass(OfficialClassIds.MINER);

        assertEquals(0.67D, config.probability("double-chance", 0.5D));
        assertEquals(Duration.ofSeconds(10), config.seconds(
                "active-seconds", Duration.ofSeconds(1), Duration.ZERO, Duration.ofMinutes(1)));
        assertTrue(config.bool("enabled", false));
        assertEquals("Gold Rush", config.text("item-name", "Fallback"));
        assertEquals(16, config.integer("ore-award-interval", 16, 1, 1_000));
    }

    @Test
    void rejectsWrongTypesAndOutOfRangeBalanceValuesWithFullPath() {
        ClassConfig badProbability = new ClassConfig(
                OfficialClassIds.MINER,
                path -> path.endsWith("double-chance") ? 1.1D : null);
        IllegalArgumentException probabilityError = assertThrows(
                IllegalArgumentException.class,
                () -> badProbability.probability("double-chance", 0.67D));
        assertTrue(probabilityError.getMessage().contains("classes.miner.double-chance"));

        ClassConfig fractionalInteger = new ClassConfig(
                OfficialClassIds.MINER,
                path -> path.endsWith("interval") ? 2.5D : null);
        assertThrows(IllegalArgumentException.class,
                () -> fractionalInteger.integer("interval", 16, 1, 100));

        ClassConfig wrongBoolean = new ClassConfig(
                OfficialClassIds.MINER,
                path -> path.endsWith("enabled") ? "yes" : null);
        assertThrows(IllegalArgumentException.class,
                () -> wrongBoolean.bool("enabled", true));
    }

    @Test
    void validatesDefaultsAsStrictlyAsOverrides() {
        ClassConfig config = new ClassConfig(OfficialClassIds.MINER, path -> null);

        assertThrows(IllegalArgumentException.class,
                () -> config.probability("chance", 1.5D));
        assertThrows(IllegalArgumentException.class,
                () -> config.integer("interval", 0, 1, 10));
        assertThrows(IllegalArgumentException.class,
                () -> config.seconds("duration", Duration.ofSeconds(20),
                        Duration.ZERO, Duration.ofSeconds(10)));
        assertThrows(IllegalArgumentException.class,
                () -> config.text("name", " "));
    }
}
