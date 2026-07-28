package dev.annihilation.anticheat.api;

import java.util.Map;
import java.util.Objects;

public record InventoryActionRequest(PlayerKey player, ActionSource source, ActionLifetime lifetime,
                                     String transactionId, Map<Integer, String> expectedSlots)
        implements TrustedServerAction {
    public InventoryActionRequest {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(lifetime, "lifetime");
        Objects.requireNonNull(transactionId, "transactionId");
        if (transactionId.isBlank() || transactionId.length() > 96) {
            throw new IllegalArgumentException("transactionId must contain 1-96 characters");
        }
        expectedSlots = Map.copyOf(Objects.requireNonNull(expectedSlots, "expectedSlots"));
        if (expectedSlots.size() > 128 || expectedSlots.entrySet().stream().anyMatch(entry ->
                entry.getKey() < -1 || entry.getKey() > 200 || entry.getValue().length() > 256)) {
            throw new IllegalArgumentException("expected slot delta is invalid");
        }
    }
}
