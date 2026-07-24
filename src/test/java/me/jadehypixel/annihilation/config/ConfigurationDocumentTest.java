package me.jadehypixel.annihilation.config;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConfigurationDocumentTest {
    @Test
    void deeplyCopiesAndExposesTypedValues() {
        List<Object> list = new ArrayList<>(List.of("one", "two"));
        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("number", 4);
        nested.put("list", list);
        Map<String, Object> source = new LinkedHashMap<>();
        source.put("nested", nested);

        ConfigurationDocument document = new ConfigurationDocument(
                new ConfigurationFileSpec("test.yml", 1, ReloadCategory.LIVE), source);
        nested.put("number", 99);
        list.add("three");

        assertEquals(4, document.integer("nested.number"));
        assertEquals(List.of("one", "two"), document.list("nested.list"));
        assertThrows(UnsupportedOperationException.class,
                () -> document.values().put("other", true));
        assertThrows(UnsupportedOperationException.class,
                () -> document.list("nested.list").add("three"));
    }

    @Test
    void rejectsLossyIntegerReadsAndWrongTypes() {
        ConfigurationDocument document = new ConfigurationDocument(
                new ConfigurationFileSpec("test.yml", 1, ReloadCategory.LIVE),
                Map.of("decimal", 1.5D, "text", "value"));

        assertThrows(IllegalArgumentException.class, () -> document.integer("decimal"));
        assertThrows(IllegalArgumentException.class, () -> document.bool("text"));
        assertThrows(IllegalArgumentException.class, () -> document.text("missing"));
    }
}
