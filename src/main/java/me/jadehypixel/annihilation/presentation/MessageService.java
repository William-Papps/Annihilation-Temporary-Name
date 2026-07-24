package me.jadehypixel.annihilation.presentation;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import java.util.Objects;

/** Renders semantic MiniMessage templates from the active immutable snapshot. */
public final class MessageService {
    private final ConfigurationDocument messages;
    private final MiniMessage miniMessage;
    private final Component prefix;

    public MessageService(ConfigurationSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        this.messages = snapshot.require("messages.yml");
        this.miniMessage = MiniMessage.miniMessage();
        this.prefix = miniMessage.deserialize(messages.text("prefix"));
    }

    public boolean enabled(String key) {
        return !template(key).isEmpty();
    }

    public Component component(String key) {
        return component(key, MessageContext.empty());
    }

    public Component component(String key, MessageContext context) {
        Objects.requireNonNull(context, "context");
        String template = template(key);
        if (template.isEmpty()) {
            return Component.empty();
        }
        TagResolver.Builder resolver = TagResolver.builder()
                .resolver(Placeholder.component("prefix", prefix));
        context.placeholders().forEach((name, value) ->
                resolver.resolver(Placeholder.component(name, value)));
        return miniMessage.deserialize(template, resolver.build());
    }

    public void send(Audience audience, String key) {
        send(audience, key, MessageContext.empty());
    }

    public void send(Audience audience, String key, MessageContext context) {
        Objects.requireNonNull(audience, "audience");
        if (enabled(key)) {
            audience.sendMessage(component(key, context));
        }
    }

    private String template(String key) {
        Objects.requireNonNull(key, "key");
        return messages.text(key);
    }
}
