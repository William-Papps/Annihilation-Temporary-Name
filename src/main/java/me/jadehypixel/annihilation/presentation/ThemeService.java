package me.jadehypixel.annihilation.presentation;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import java.util.Objects;

/** Applies centrally configured semantic presentation styles. */
public final class ThemeService {
    private final ConfigurationDocument theme;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public ThemeService(ConfigurationSnapshot snapshot) {
        this.theme = Objects.requireNonNull(snapshot, "snapshot").require("theme.yml");
    }

    public Component apply(ThemeRole role, Component content) {
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(content, "content");
        String opening = theme.text("styles." + role.path());
        return miniMessage.deserialize(opening + "<content>", Placeholder.component("content", content));
    }

    public Component text(ThemeRole role, String content) {
        return apply(role, Component.text(Objects.requireNonNull(content, "content")));
    }
}
