package dev.annihilation.anticheat.bridge;

import dev.annihilation.anticheat.common.evidence.EvidenceSeverity;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

final class BridgeConfigurationService {
    private final JavaPlugin plugin;
    private volatile BridgeConfiguration current;

    BridgeConfigurationService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    BridgeConfiguration initialize() {
        plugin.saveDefaultConfig();
        migrateLegacyConfiguration();
        migrateBridgeV1Configuration();
        current = load();
        return current;
    }

    BridgeConfiguration current() {
        BridgeConfiguration snapshot = current;
        if (snapshot == null) {
            throw new IllegalStateException("configuration has not been initialized");
        }
        return snapshot;
    }

    boolean reload() {
        try {
            BridgeConfiguration candidate = load();
            current = candidate;
            return true;
        } catch (IllegalArgumentException exception) {
            plugin.getLogger().warning("Configuration reload rejected; previous settings remain active: "
                    + exception.getMessage());
            return false;
        }
    }

    private void migrateLegacyConfiguration() {
        File file = new File(plugin.getDataFolder(), "config.yml");
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
            if (yaml.contains("observation-only") || !isLegacyConfiguration(yaml)) {
                return;
            }
            Path source = file.toPath();
            Path backup = availableLegacyBackup(source.getParent());
            Files.copy(source, backup);
            plugin.saveResource("config.yml", true);
            plugin.getLogger().warning(
                    "Migrated the legacy custom-anticheat config to the Grim bridge "
                            + "defaults. Previous config backed up to "
                            + backup.getFileName() + ".");
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalArgumentException(
                    "legacy config.yml could not be safely migrated", exception);
        }
    }

    static boolean isLegacyConfiguration(YamlConfiguration yaml) {
        return "SHADOW".equalsIgnoreCase(yaml.getString("mode", ""))
                && (yaml.contains("packet-mailbox-capacity")
                || yaml.contains("replay-recording")
                || yaml.getInt("config-version") == 2);
    }

    private void migrateBridgeV1Configuration() {
        File file = new File(plugin.getDataFolder(), "config.yml");
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
            if (!migrateBridgeV1(yaml)) {
                return;
            }
            Path source = file.toPath();
            Path backup = availableBackup(source.getParent(), "config.bridge-v1");
            Files.copy(source, backup);
            yaml.save(file);
            plugin.getLogger().warning(
                    "Migrated bridge config version 1 to version 2. Previous config "
                            + "backed up to " + backup.getFileName() + ".");
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalArgumentException(
                    "bridge config version 1 could not be safely migrated", exception);
        }
    }

    static boolean migrateBridgeV1(YamlConfiguration yaml) {
        if (yaml.getInt("config-version") != 1
                || !yaml.getBoolean("observation-only")) {
            return false;
        }
        yaml.set("config-version", 2);
        yaml.set("automatic-punishments", false);
        yaml.set("observation-only", null);
        yaml.set("prevention.reach", yaml.getBoolean("prevention.reach", true));
        yaml.set("prevention.fast-break",
                yaml.getBoolean("prevention.fast-break", true));
        replaceUnchanged(yaml, "staff-alerts.duplicate-window-millis",
                2_500L, 10_000L);
        replaceUnchanged(yaml, "staff-alerts.per-player-cooldown-millis",
                3_000L, 10_000L);
        replaceUnchanged(yaml, "staff-alerts.per-check-cooldown-millis",
                5_000L, 15_000L);
        return true;
    }

    private static void replaceUnchanged(
            YamlConfiguration yaml,
            String path,
            long previousDefault,
            long replacementDefault) {
        if (yaml.getLong(path) == previousDefault) {
            yaml.set(path, replacementDefault);
        }
    }

    private static Path availableLegacyBackup(Path directory) throws IOException {
        return availableBackup(directory, "config.legacy-v2");
    }

    private static Path availableBackup(Path directory, String baseName) throws IOException {
        Files.createDirectories(directory);
        Path candidate = directory.resolve(baseName + ".yml");
        int suffix = 1;
        while (Files.exists(candidate)) {
            candidate = directory.resolve(baseName + "-" + suffix + ".yml");
            suffix++;
            if (suffix > 1_000) {
                throw new IOException("too many legacy configuration backups");
            }
        }
        return candidate;
    }

    private BridgeConfiguration load() {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(new File(plugin.getDataFolder(), "config.yml"));
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalArgumentException("config.yml could not be parsed", exception);
        }
        if (!yaml.contains("automatic-punishments")
                && !yaml.contains("observation-only")) {
            throw new IllegalArgumentException("automatic-punishments is required");
        }
        if (yaml.getBoolean("automatic-punishments", false)) {
            throw new IllegalArgumentException("automatic-punishments must remain false");
        }
        if (yaml.contains("observation-only") && !yaml.getBoolean("observation-only")) {
            throw new IllegalArgumentException(
                    "legacy observation-only must remain true when present");
        }
        Set<String> allowlist = yaml.getStringList("allowlist").stream()
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
        BridgeConfiguration.EvidenceSettings evidence = new BridgeConfiguration.EvidenceSettings(
                yaml.getInt("evidence.per-player-capacity"),
                yaml.getInt("evidence.persistence-queue-capacity"),
                yaml.getInt("evidence.retention-hours"),
                Duration.ofSeconds(yaml.getLong("evidence.half-life-seconds")),
                yaml.getDouble("evidence.medium-score"),
                yaml.getDouble("evidence.high-score"),
                yaml.getDouble("evidence.critical-score"));
        BridgeConfiguration.StaffAlertSettings staff =
                new BridgeConfiguration.StaffAlertSettings(
                        yaml.getBoolean("staff-alerts.enabled"),
                        severity(yaml, "staff-alerts.minimum-severity"),
                        Duration.ofMillis(yaml.getLong("staff-alerts.duplicate-window-millis")),
                        Duration.ofMillis(yaml.getLong("staff-alerts.per-player-cooldown-millis")),
                        Duration.ofMillis(yaml.getLong("staff-alerts.per-check-cooldown-millis")),
                        yaml.getBoolean("staff-alerts.verbose-default"));
        String secretEnvironment = required(yaml, "discord.feed.secret-environment");
        if (!secretEnvironment.matches("[A-Z][A-Z0-9_]{2,63}")) {
            throw new IllegalArgumentException("discord.feed.secret-environment is invalid");
        }
        String secretFile = required(yaml, "discord.feed.secret-file");
        if (!secretFile.matches("[A-Za-z0-9._-]{1,128}")) {
            throw new IllegalArgumentException("discord.feed.secret-file must be a simple file name");
        }
        String secret = resolveSecret(secretEnvironment, secretFile);
        BridgeConfiguration.DiscordSettings discord = new BridgeConfiguration.DiscordSettings(
                yaml.getBoolean("discord.enabled"),
                yaml.getString("discord.channel-id", ""),
                severity(yaml, "discord.minimum-severity"),
                yaml.getDouble("discord.movement-minimum-score", 16.0D),
                yaml.getInt("discord.queue-capacity"),
                yaml.getInt("discord.maximum-messages-per-minute"),
                yaml.getBoolean("discord.mention-role-enabled"),
                yaml.getString("discord.mention-role-id", ""),
                required(yaml, "discord.feed.host"),
                yaml.getInt("discord.feed.port"),
                secret,
                secretFile);
        BridgeConfiguration.PermissionSettings permissions =
                new BridgeConfiguration.PermissionSettings(
                        required(yaml, "permissions.alerts"),
                        required(yaml, "permissions.verbose"),
                        required(yaml, "permissions.inspect"),
                        required(yaml, "permissions.admin"));
        BridgeConfiguration.PreventionSettings prevention =
                new BridgeConfiguration.PreventionSettings(
                        yaml.getBoolean("prevention.reach", true),
                        yaml.getBoolean("prevention.fast-break", true));
        return new BridgeConfiguration(
                yaml.getInt("flag-queue-capacity"),
                yaml.getInt("maximum-drain-per-tick"),
                allowlist,
                evidence,
                staff,
                discord,
                prevention,
                permissions);
    }

    private String resolveSecret(String environmentName, String fileName) {
        String environment = System.getenv(environmentName);
        if (environment != null && !environment.isBlank()) {
            return environment.trim();
        }
        Path destination = plugin.getDataFolder().toPath().resolve(fileName).normalize();
        if (!destination.getParent().equals(plugin.getDataFolder().toPath().normalize())) {
            throw new IllegalArgumentException("feed secret file escapes the plugin data directory");
        }
        try {
            Files.createDirectories(destination.getParent());
            if (Files.isRegularFile(destination)) {
                String existing = Files.readString(destination, StandardCharsets.UTF_8).trim();
                if (existing.length() >= 32 && existing.length() <= 256) {
                    return existing;
                }
                throw new IllegalArgumentException("existing feed secret must contain 32-256 characters");
            }
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            String generated = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
            Path temporary = destination.resolveSibling(destination.getFileName() + ".tmp");
            Files.writeString(temporary, generated + System.lineSeparator(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
            plugin.getLogger().info("Generated an untracked anticheat feed secret at " + destination);
            return generated;
        } catch (IOException exception) {
            throw new IllegalArgumentException("could not load or create the local feed secret", exception);
        }
    }

    private static EvidenceSeverity severity(YamlConfiguration yaml, String path) {
        try {
            return EvidenceSeverity.valueOf(required(yaml, path).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(path + " must be LOW, MEDIUM, HIGH, or CRITICAL", exception);
        }
    }

    private static String required(YamlConfiguration yaml, String path) {
        String value = yaml.getString(path);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(path + " is required");
        }
        return value.trim();
    }
}
