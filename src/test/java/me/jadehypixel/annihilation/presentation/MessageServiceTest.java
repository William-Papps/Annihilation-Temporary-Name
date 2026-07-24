package me.jadehypixel.annihilation.presentation;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationFileSpec;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;
import me.jadehypixel.annihilation.config.ReloadCategory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class MessageServiceTest {
    @Test
    void rendersPrefixAndTypedComponentPlaceholders() {
        MessageService service = service(Map.of(
                "config-version", 1,
                "prefix", "<gold>[A]</gold> ",
                "test", Map.of("message", "<prefix><green>Hello <player></green>")));

        Component component = service.component("test.message", MessageContext.builder()
                .text("player", "Alex")
                .build());

        assertEquals("[A] Hello Alex", PlainTextComponentSerializer.plainText().serialize(component));
    }

    @Test
    void emptyTemplateDisablesEmission() {
        MessageService service = service(Map.of(
                "config-version", 1, "prefix", "", "test", Map.of("message", "")));

        assertFalse(service.enabled("test.message"));
        assertEquals(Component.empty(), service.component("test.message"));
    }

    private static MessageService service(Map<String, Object> values) {
        ConfigurationDocument messages = new ConfigurationDocument(
                new ConfigurationFileSpec("messages.yml", 1, ReloadCategory.LIVE), values);
        return new MessageService(new ConfigurationSnapshot(
                1L, Instant.EPOCH, Map.of("messages.yml", messages)));
    }
}
