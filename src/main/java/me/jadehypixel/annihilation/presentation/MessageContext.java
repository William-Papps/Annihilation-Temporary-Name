package me.jadehypixel.annihilation.presentation;

import net.kyori.adventure.text.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Typed component placeholders supplied while rendering one semantic message. */
public final class MessageContext {
    private static final MessageContext EMPTY = new MessageContext(Map.of());
    private final Map<String, Component> placeholders;

    private MessageContext(Map<String, Component> placeholders) {
        this.placeholders = Collections.unmodifiableMap(new LinkedHashMap<>(placeholders));
    }

    public static MessageContext empty() {
        return EMPTY;
    }

    public static Builder builder() {
        return new Builder();
    }

    Map<String, Component> placeholders() {
        return placeholders;
    }

    public static final class Builder {
        private final Map<String, Component> placeholders = new LinkedHashMap<>();

        public Builder component(String name, Component value) {
            validateName(name);
            placeholders.put(name, Objects.requireNonNull(value, "value"));
            return this;
        }

        public Builder text(String name, String value) {
            return component(name, Component.text(Objects.requireNonNull(value, "value")));
        }

        public Builder number(String name, Number value) {
            return text(name, Objects.requireNonNull(value, "value").toString());
        }

        public MessageContext build() {
            return placeholders.isEmpty() ? EMPTY : new MessageContext(placeholders);
        }

        private static void validateName(String name) {
            Objects.requireNonNull(name, "name");
            if (!name.matches("[a-z][a-z0-9_-]*")) {
                throw new IllegalArgumentException("Invalid message placeholder name: " + name);
            }
        }
    }
}
