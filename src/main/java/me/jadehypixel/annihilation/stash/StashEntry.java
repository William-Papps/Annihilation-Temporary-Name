package me.jadehypixel.annihilation.stash;

import org.bukkit.inventory.ItemStack;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** One exact, expiring item delivery. */
public record StashEntry(
        UUID id,
        UUID owner,
        ItemStack item,
        Instant createdAt,
        Instant expiresAt,
        StashSourceType sourceType,
        String sourceId,
        String matchId,
        Optional<String> bossType,
        Optional<UUID> encounterId
) {
    public StashEntry {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(owner, "owner");
        item = Objects.requireNonNull(item, "item").clone();
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(expiresAt, "expiresAt");
        if (!expiresAt.isAfter(createdAt)) {
            throw new IllegalArgumentException("Stash expiry must be after creation");
        }
        Objects.requireNonNull(sourceType, "sourceType");
        sourceId = requireText(sourceId, "sourceId");
        matchId = requireText(matchId, "matchId");
        bossType = Objects.requireNonNull(bossType, "bossType")
                .map(value -> requireText(value, "bossType"));
        encounterId = Objects.requireNonNull(encounterId, "encounterId");
    }

    @Override
    public ItemStack item() {
        return item.clone();
    }

    public boolean expiredAt(Instant now) {
        return !expiresAt.isAfter(Objects.requireNonNull(now, "now"));
    }

    private static String requireText(String value, String name) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException(name + " cannot be blank");
        }
        return checked;
    }
}
