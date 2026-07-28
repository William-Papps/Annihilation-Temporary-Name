package dev.annihilation.anticheat.api;

import java.util.UUID;

public interface TrustedActionHandle {
    UUID id();

    long startTick();

    long expiryTick();

    long registeredAtNanos();

    long expiresAtNanos();

    ActionStatus status();

    boolean markApplied();

    boolean cancel();

    boolean revoke();
}
