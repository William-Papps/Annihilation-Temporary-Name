package me.jadehypixel.annihilation.stash;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Server-thread-owned temporary item storage with exact ItemStack persistence.
 * Claims are check-and-remove transactions and never partially insert a stack.
 */
public final class ItemStashService {
    private final Path file;
    private final Clock clock;
    private Duration defaultExpiry;
    private final Logger logger;
    private final Map<UUID, StashEntry> entries = new HashMap<>();

    public ItemStashService(
            Path dataDirectory,
            Duration defaultExpiry,
            Logger logger
    ) {
        this(dataDirectory, defaultExpiry, logger, Clock.systemUTC());
    }

    ItemStashService(
            Path dataDirectory,
            Duration defaultExpiry,
            Logger logger,
            Clock clock
    ) {
        Path root = Objects.requireNonNull(dataDirectory, "dataDirectory")
                .toAbsolutePath().normalize();
        this.file = root.resolve("runtime").resolve("item-stash.yml").normalize();
        if (!file.startsWith(root)) {
            throw new IllegalArgumentException("Stash file escapes plugin data directory");
        }
        this.defaultExpiry = positive(defaultExpiry, "defaultExpiry");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public synchronized void replaceDefaultExpiry(Duration defaultExpiry) {
        this.defaultExpiry = positive(defaultExpiry, "defaultExpiry");
    }

    public synchronized void load() {
        entries.clear();
        if (!Files.isRegularFile(file)) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
        ConfigurationSection section = yaml.getConfigurationSection("entries");
        if (section == null) {
            return;
        }
        Instant now = clock.instant();
        for (String key : section.getKeys(false)) {
            try {
                StashEntry entry = decode(yaml, "entries." + key);
                if (!entry.expiredAt(now)) {
                    entries.put(entry.id(), entry);
                }
            } catch (RuntimeException exception) {
                logger.log(Level.WARNING, "Skipped invalid stash entry " + key, exception);
            }
        }
        persist();
    }

    public synchronized StashEntry store(
            UUID owner,
            ItemStack item,
            StashSourceType sourceType,
            String sourceId,
            String matchId,
            Optional<String> bossType,
            Optional<UUID> encounterId
    ) {
        return store(owner, item, defaultExpiry, sourceType, sourceId, matchId,
                bossType, encounterId);
    }

    public synchronized StashEntry store(
            UUID owner,
            ItemStack item,
            Duration lifetime,
            StashSourceType sourceType,
            String sourceId,
            String matchId,
            Optional<String> bossType,
            Optional<UUID> encounterId
    ) {
        Instant created = clock.instant();
        StashEntry entry = new StashEntry(
                UUID.randomUUID(),
                owner,
                item,
                created,
                created.plus(positive(lifetime, "lifetime")),
                sourceType,
                sourceId,
                matchId,
                bossType,
                encounterId);
        entries.put(entry.id(), entry);
        try {
            persist();
        } catch (RuntimeException exception) {
            logger.log(Level.SEVERE,
                    "Stash entry is available in memory but could not be persisted "
                            + entry.id(),
                    exception);
        }
        return entry;
    }

    public synchronized List<StashEntry> entries(UUID owner) {
        purgeExpired(false);
        return entries.values().stream()
                .filter(entry -> entry.owner().equals(owner))
                .sorted(Comparator.comparing(StashEntry::createdAt))
                .toList();
    }

    public synchronized ClaimResult claim(UUID owner, UUID entryId, Inventory inventory) {
        purgeExpired(false);
        StashEntry entry = entries.get(Objects.requireNonNull(entryId, "entryId"));
        if (entry == null) {
            return ClaimResult.MISSING_OR_EXPIRED;
        }
        if (!entry.owner().equals(Objects.requireNonNull(owner, "owner"))) {
            return ClaimResult.NOT_OWNER;
        }
        ItemStack reward = entry.item();
        if (!canFit(Objects.requireNonNull(inventory, "inventory"), reward)) {
            return ClaimResult.INVENTORY_FULL;
        }
        ItemStack[] before = cloneContents(inventory.getStorageContents());
        Map<Integer, ItemStack> leftovers = inventory.addItem(reward);
        if (!leftovers.isEmpty()) {
            logger.severe("Inventory changed during stash claim " + entryId
                    + "; retaining the entry for operator recovery.");
            inventory.setStorageContents(before);
            return ClaimResult.INVENTORY_FULL;
        }
        entries.remove(entryId);
        try {
            persist();
        } catch (RuntimeException exception) {
            entries.put(entryId, entry);
            inventory.setStorageContents(before);
            logger.log(Level.SEVERE,
                    "Rolled back stash claim after persistence failure " + entryId,
                    exception);
            return ClaimResult.PERSISTENCE_FAILED;
        }
        return ClaimResult.CLAIMED;
    }

    public synchronized int purgeMatch(String matchId) {
        String checked = Objects.requireNonNull(matchId, "matchId");
        int before = entries.size();
        entries.values().removeIf(entry -> entry.matchId().equals(checked));
        if (entries.size() != before) {
            persist();
        }
        return before - entries.size();
    }

    public synchronized int purgeExpired() {
        return purgeExpired(true);
    }

    public synchronized void close() {
        purgeExpired(false);
        persist();
    }

    public static boolean canFit(Inventory inventory, ItemStack incoming) {
        ItemStack reward = Objects.requireNonNull(incoming, "incoming");
        int remaining = reward.getAmount();
        for (ItemStack slot : Objects.requireNonNull(inventory, "inventory").getStorageContents()) {
            if (slot == null || slot.getType().isAir()) {
                remaining -= reward.getMaxStackSize();
            } else if (slot.isSimilar(reward)) {
                remaining -= Math.max(0, slot.getMaxStackSize() - slot.getAmount());
            }
            if (remaining <= 0) {
                return true;
            }
        }
        return false;
    }

    private static ItemStack[] cloneContents(ItemStack[] contents) {
        ItemStack[] clone = new ItemStack[contents.length];
        for (int index = 0; index < contents.length; index++) {
            clone[index] = contents[index] == null ? null : contents[index].clone();
        }
        return clone;
    }

    private int purgeExpired(boolean save) {
        int before = entries.size();
        Instant now = clock.instant();
        entries.values().removeIf(entry -> entry.expiredAt(now));
        if (save && entries.size() != before) {
            persist();
        }
        return before - entries.size();
    }

    private void persist() {
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.set("version", 1);
            for (StashEntry entry : entries.values()) {
                String path = "entries." + entry.id();
                yaml.set(path + ".owner", entry.owner().toString());
                yaml.set(path + ".item", Base64.getEncoder()
                        .encodeToString(entry.item().serializeAsBytes()));
                yaml.set(path + ".created-at", entry.createdAt().toEpochMilli());
                yaml.set(path + ".expires-at", entry.expiresAt().toEpochMilli());
                yaml.set(path + ".source-type", entry.sourceType().name());
                yaml.set(path + ".source-id", entry.sourceId());
                yaml.set(path + ".match-id", entry.matchId());
                entry.bossType().ifPresent(value -> yaml.set(path + ".boss-type", value));
                entry.encounterId().ifPresent(value ->
                        yaml.set(path + ".encounter-id", value.toString()));
            }
            writeAtomically(yaml.saveToString());
        } catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("Could not persist the temporary item stash", exception);
        }
    }

    private void writeAtomically(String contents) throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), "item-stash-", ".tmp");
        try {
            Files.writeString(temporary, contents, StandardCharsets.UTF_8);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static StashEntry decode(YamlConfiguration yaml, String path) {
        UUID id = UUID.fromString(path.substring(path.lastIndexOf('.') + 1));
        String boss = yaml.getString(path + ".boss-type");
        String encounter = yaml.getString(path + ".encounter-id");
        byte[] serialized = Base64.getDecoder().decode(required(yaml, path + ".item"));
        return new StashEntry(
                id,
                UUID.fromString(required(yaml, path + ".owner")),
                ItemStack.deserializeBytes(serialized),
                Instant.ofEpochMilli(yaml.getLong(path + ".created-at")),
                Instant.ofEpochMilli(yaml.getLong(path + ".expires-at")),
                StashSourceType.valueOf(required(yaml, path + ".source-type")),
                required(yaml, path + ".source-id"),
                required(yaml, path + ".match-id"),
                Optional.ofNullable(boss),
                encounter == null ? Optional.empty() : Optional.of(UUID.fromString(encounter)));
    }

    private static String required(YamlConfiguration yaml, String path) {
        String value = yaml.getString(path);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing stash value " + path);
        }
        return value;
    }

    private static Duration positive(Duration value, String name) {
        Duration checked = Objects.requireNonNull(value, name);
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return checked;
    }

    public enum ClaimResult {
        CLAIMED,
        INVENTORY_FULL,
        MISSING_OR_EXPIRED,
        NOT_OWNER,
        PERSISTENCE_FAILED
    }
}
