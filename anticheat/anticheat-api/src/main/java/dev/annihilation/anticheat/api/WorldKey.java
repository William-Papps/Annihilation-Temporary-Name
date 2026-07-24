package dev.annihilation.anticheat.api;

import java.util.Objects;

public record WorldKey(String value) {
    public WorldKey {
        Objects.requireNonNull(value, "value");
        if (value.isBlank() || value.length() > 128) {
            throw new IllegalArgumentException("world key must contain 1-128 characters");
        }
    }
}
