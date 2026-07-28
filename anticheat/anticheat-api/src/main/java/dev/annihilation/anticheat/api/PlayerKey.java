package dev.annihilation.anticheat.api;

import java.util.Objects;
import java.util.UUID;

public record PlayerKey(UUID uuid) {
    public PlayerKey {
        Objects.requireNonNull(uuid, "uuid");
    }
}
