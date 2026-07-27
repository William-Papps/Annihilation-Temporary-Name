package me.jadehypixel.annihilation.boss.loot;

import me.jadehypixel.annihilation.boss.BossType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;
import java.util.random.RandomGenerator;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Atomic exact-ItemStack persistence for boss-specific team reward pools. */
public final class BossBuffLootRepository {
    private final Path file;
    private final Logger logger;
    private final Map<BossType, List<BossBuffLootEntry>> pools =
            new EnumMap<>(BossType.class);

    public BossBuffLootRepository(Path dataDirectory, Logger logger) {
        this.file = Objects.requireNonNull(dataDirectory, "dataDirectory")
                .toAbsolutePath().normalize()
                .resolve("rewards").resolve("boss-buff-loot.yml");
        this.logger = Objects.requireNonNull(logger, "logger");
        load();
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
            List<BossBuffLootEntry> entries = new ArrayList<>();
            for (String id : section.getKeys(false)) {
                String path = section.getCurrentPath() + "." + id;
                try {
                    String encoded = yaml.getString(path + ".item");
                    String provider = yaml.getString(path + ".provider");
                    entries.add(new BossBuffLootEntry(
                            id,
                            encoded == null ? Optional.empty() : Optional.of(
                                    ItemStack.deserializeBytes(
                                            Base64.getDecoder().decode(encoded))),
                            Optional.ofNullable(provider),
                            yaml.getInt(path + ".weight", 1),
                            yaml.getBoolean(path + ".enabled", true),
                            Optional.ofNullable(yaml.getString(path + ".ability-handler")),
                            yaml.contains(path + ".duration-seconds")
                                    ? Optional.of(Duration.ofSeconds(
                                            yaml.getLong(path + ".duration-seconds")))
                                    : Optional.empty(),
                            stringMap(yaml.getConfigurationSection(
                                    path + ".team-metadata"))));
                } catch (RuntimeException exception) {
                    logger.log(Level.WARNING,
                            "Skipped invalid " + type.id() + " Boss Buff entry " + id,
                            exception);
                }
            }
            pools.put(type, List.copyOf(entries));
        }
    }

    public synchronized Optional<ItemStack> selectTemplate(
            BossType type,
            RandomGenerator random
    ) {
        List<BossBuffLootEntry> available = pools.getOrDefault(type, List.of())
                .stream()
                .filter(BossBuffLootEntry::enabled)
                .filter(entry -> entry.template().isPresent())
                .toList();
        if (available.isEmpty()) {
            return Optional.empty();
        }
        int total = available.stream().mapToInt(BossBuffLootEntry::weight).sum();
        int roll = random.nextInt(total);
        for (BossBuffLootEntry entry : available) {
            roll -= entry.weight();
            if (roll < 0) {
                return entry.template();
            }
        }
        throw new IllegalStateException("Boss Buff selection exhausted");
    }

    public synchronized List<BossBuffLootEntry> entries(BossType type) {
        return pools.getOrDefault(type, List.of());
    }

    public synchronized void replace(BossType type, List<ItemStack> templates) {
        List<BossBuffLootEntry> entries = new ArrayList<>();
        List<BossBuffLootEntry> unmatched = new ArrayList<>(
                pools.getOrDefault(Objects.requireNonNull(type, "type"), List.of()));
        for (ItemStack template : templates) {
            if (template == null || template.getType().isAir()) {
                continue;
            }
            BossBuffLootEntry retained = unmatched.stream()
                    .filter(existing -> existing.template()
                            .filter(template::equals).isPresent())
                    .findFirst()
                    .orElse(null);
            if (retained != null) {
                unmatched.remove(retained);
                entries.add(new BossBuffLootEntry(
                        retained.id(),
                        Optional.of(template),
                        Optional.empty(),
                        retained.weight(),
                        retained.enabled(),
                        retained.abilityHandlerId(),
                        retained.duration(),
                        retained.teamMetadata()));
            } else {
                entries.add(new BossBuffLootEntry(
                        "entry_" + java.util.UUID.randomUUID().toString()
                                .replace("-", "").substring(0, 12),
                        Optional.of(template),
                        Optional.empty(),
                        1,
                        true,
                        Optional.empty(),
                        Optional.empty(),
                        Map.of()));
            }
        }
        pools.put(type, List.copyOf(entries));
        save();
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("version", 1);
        pools.forEach((type, entries) -> {
            for (BossBuffLootEntry entry : entries) {
                String path = "pools." + type.id() + "." + entry.id();
                entry.template().ifPresent(item -> yaml.set(
                        path + ".item",
                        Base64.getEncoder().encodeToString(item.serializeAsBytes())));
                entry.rewardProviderId().ifPresent(provider ->
                        yaml.set(path + ".provider", provider));
                yaml.set(path + ".weight", entry.weight());
                yaml.set(path + ".enabled", entry.enabled());
                entry.abilityHandlerId().ifPresent(handler ->
                        yaml.set(path + ".ability-handler", handler));
                entry.duration().ifPresent(duration ->
                        yaml.set(path + ".duration-seconds", duration.toSeconds()));
                if (!entry.teamMetadata().isEmpty()) {
                    yaml.createSection(path + ".team-metadata", entry.teamMetadata());
                }
            }
        });
        try {
            Files.createDirectories(file.getParent());
            Path temp = Files.createTempFile(file.getParent(), "boss-buff-loot-", ".tmp");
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
            throw new IllegalStateException("Could not persist Boss Buff pools", exception);
        }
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
