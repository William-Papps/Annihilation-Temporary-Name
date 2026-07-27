package me.jadehypixel.annihilation.boss.loot;

import me.jadehypixel.annihilation.boss.BossType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.random.RandomGenerator;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Atomic exact-ItemStack persistence for boss-specific Legendary pools. */
public final class BossLootRepository {
    private final Path file;
    private final Logger logger;
    private final Map<BossType, List<BossLootEntry>> pools =
            new EnumMap<>(BossType.class);

    public BossLootRepository(Path dataDirectory, Logger logger) {
        Path root = Objects.requireNonNull(dataDirectory, "dataDirectory")
                .toAbsolutePath().normalize();
        this.file = root.resolve("rewards").resolve("boss-legendary-loot.yml").normalize();
        this.logger = Objects.requireNonNull(logger, "logger");
        for (BossType type : BossType.values()) {
            pools.put(type, List.of());
        }
    }

    public synchronized void load() {
        for (BossType type : BossType.values()) {
            pools.put(type, List.of());
        }
        if (!Files.isRegularFile(file)) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
        for (BossType type : BossType.values()) {
            ConfigurationSection section = yaml.getConfigurationSection(
                    "pools." + type.id());
            if (section == null) {
                continue;
            }
            List<BossLootEntry> entries = new ArrayList<>();
            for (String id : section.getKeys(false)) {
                String path = section.getCurrentPath() + "." + id;
                try {
                    entries.add(new BossLootEntry(
                            id,
                            ItemStack.deserializeBytes(Base64.getDecoder()
                                    .decode(required(yaml, path + ".item"))),
                            yaml.getInt(path + ".weight", 1),
                            yaml.getBoolean(path + ".enabled", true),
                            yaml.getInt(path + ".minimum-phase", 1),
                            stringMap(yaml.getConfigurationSection(
                                    path + ".metadata"))));
                } catch (RuntimeException exception) {
                    logger.log(Level.WARNING,
                            "Skipped invalid " + type.id() + " Legendary entry " + id,
                            exception);
                }
            }
            pools.put(type, List.copyOf(entries));
        }
    }

    public synchronized List<BossLootEntry> entries(BossType type) {
        return pools.getOrDefault(type, List.of());
    }

    public synchronized void replace(BossType type, List<ItemStack> templates) {
        List<BossLootEntry> entries = new ArrayList<>();
        List<BossLootEntry> unmatched = new ArrayList<>(
                pools.getOrDefault(Objects.requireNonNull(type, "type"), List.of()));
        for (ItemStack template : templates) {
            if (template == null || template.getType().isAir()) {
                continue;
            }
            BossLootEntry retained = unmatched.stream()
                    .filter(existing -> existing.template().equals(template))
                    .findFirst()
                    .orElse(null);
            if (retained != null) {
                unmatched.remove(retained);
                entries.add(new BossLootEntry(
                        retained.id(),
                        template,
                        retained.weight(),
                        retained.enabled(),
                        retained.minimumPhase(),
                        retained.metadata()));
            } else {
                entries.add(new BossLootEntry(
                        "entry_" + java.util.UUID.randomUUID().toString()
                                .replace("-", "").substring(0, 12),
                        template,
                        1,
                        true,
                        1,
                        Map.of()));
            }
        }
        pools.put(type, List.copyOf(entries));
        save();
    }

    public synchronized Optional<ItemStack> select(
            BossType type,
            int phase,
            RandomGenerator random
    ) {
        List<BossLootEntry> available = entries(type).stream()
                .filter(BossLootEntry::enabled)
                .filter(entry -> phase >= entry.minimumPhase())
                .toList();
        if (available.isEmpty()) {
            return Optional.empty();
        }
        int total = available.stream().mapToInt(BossLootEntry::weight).sum();
        int roll = Objects.requireNonNull(random, "random").nextInt(total);
        for (BossLootEntry entry : available) {
            roll -= entry.weight();
            if (roll < 0) {
                return Optional.of(entry.template());
            }
        }
        throw new IllegalStateException("Boss loot selection exhausted");
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("version", 1);
        pools.forEach((type, entries) -> {
            for (BossLootEntry entry : entries) {
                String path = "pools." + type.id() + "." + entry.id();
                yaml.set(path + ".item", Base64.getEncoder()
                        .encodeToString(entry.template().serializeAsBytes()));
                yaml.set(path + ".weight", entry.weight());
                yaml.set(path + ".enabled", entry.enabled());
                yaml.set(path + ".minimum-phase", entry.minimumPhase());
                if (!entry.metadata().isEmpty()) {
                    yaml.createSection(path + ".metadata", entry.metadata());
                }
            }
        });
        try {
            Files.createDirectories(file.getParent());
            Path temp = Files.createTempFile(file.getParent(), "boss-loot-", ".tmp");
            try {
                Files.writeString(temp, yaml.saveToString(), StandardCharsets.UTF_8);
                try {
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE,
                            StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not persist boss Legendary pools", exception);
        }
    }

    private static String required(YamlConfiguration yaml, String path) {
        String value = yaml.getString(path);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing value " + path);
        }
        return value;
    }

    private static Map<String, String> stringMap(ConfigurationSection section) {
        if (section == null) {
            return Map.of();
        }
        Map<String, String> values = new java.util.LinkedHashMap<>();
        for (String key : section.getKeys(false)) {
            Object value = section.get(key);
            if (value != null) {
                values.put(key, String.valueOf(value));
            }
        }
        return Map.copyOf(values);
    }
}
