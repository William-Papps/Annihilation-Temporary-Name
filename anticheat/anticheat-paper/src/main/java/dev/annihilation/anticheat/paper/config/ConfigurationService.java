package dev.annihilation.anticheat.paper.config;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import dev.annihilation.anticheat.common.config.ReloadableSnapshot;
import java.time.Duration;
import java.util.EnumMap;
import dev.annihilation.anticheat.common.evidence.EvidenceSeverity;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class ConfigurationService {
    private static final List<String> RESOURCES = List.of(
            "config.yml", "punishments.yml", "messages.yml", "alerts.yml", "compatibility.yml",
            "performance.yml", "logging.yml", "checks/movement.yml", "checks/combat.yml",
            "checks/timer.yml", "checks/velocity.yml", "checks/packet.yml", "checks/interaction.yml",
            "checks/inventory.yml", "discord.yml");
    private final JavaPlugin plugin;
    private final ReloadableSnapshot<AnticheatConfiguration> current = new ReloadableSnapshot<>();

    public ConfigurationService(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    public AnticheatConfiguration initialize() {
        RESOURCES.forEach(this::saveIfMissing);
        RESOURCES.forEach(this::mergeBundledDefaults);
        return current.initialize(this::loadCandidate);
    }

    public boolean reload() {
        try {
            if (!current.reload(this::loadCandidate)) {
                plugin.getLogger().warning("Configuration reload rejected; retaining last valid snapshot.");
                return false;
            }
            return true;
        } catch (IllegalArgumentException exception) {
            plugin.getLogger().warning("Configuration reload rejected; retaining last valid snapshot: "
                    + exception.getMessage());
            return false;
        }
    }

    public AnticheatConfiguration current() {
        return current.current();
    }

    private AnticheatConfiguration loadCandidate() {
        YamlConfiguration root = load("config.yml");
        YamlConfiguration punishments = load("punishments.yml");
        YamlConfiguration alerts = load("alerts.yml");
        YamlConfiguration discord = load("discord.yml");
        YamlConfiguration performance = load("performance.yml");
        YamlConfiguration logging = load("logging.yml");
        YamlConfiguration messages = load("messages.yml");
        YamlConfiguration movement = load("checks/movement.yml");
        YamlConfiguration timer = load("checks/timer.yml");
        YamlConfiguration velocity = load("checks/velocity.yml");
        YamlConfiguration packet = load("checks/packet.yml");
        YamlConfiguration combat = load("checks/combat.yml");
        YamlConfiguration interaction = load("checks/interaction.yml");
        boolean punishmentEnabled = punishments.getBoolean("enabled") || punishments.getBoolean("setback")
                || punishments.getBoolean("kick") || punishments.getBoolean("command-dispatch")
                || punishments.getBoolean("ban");
        if (root.getBoolean("privacy.store-ip-addresses")) {
            throw new IllegalArgumentException("IP address storage is prohibited");
        }
        EnumMap<EvidenceSeverity, String> colours = new EnumMap<>(EvidenceSeverity.class);
        for (EvidenceSeverity severity : EvidenceSeverity.values()) {
            colours.put(severity, required(alerts, "colours." + severity.name()));
        }
        AnticheatConfiguration.EvidenceSettings evidenceSettings = new AnticheatConfiguration.EvidenceSettings(
                performance.getInt("history.evidence-per-player"), logging.getInt("evidence.queue-capacity"),
                root.getInt("privacy.evidence-retention-hours"),
                Duration.ofSeconds(logging.getLong("evidence.half-life-seconds")),
                logging.getDouble("evidence.severity.medium-score"),
                logging.getDouble("evidence.severity.high-score"),
                logging.getDouble("evidence.severity.critical-score"));
        AnticheatConfiguration.AlertSettings alertSettings = new AnticheatConfiguration.AlertSettings(
                alerts.getBoolean("enabled"), alerts.getBoolean("verbose-default"),
                alerts.getBoolean("include-experimental"), severity(alerts, "minimum-severity"),
                Duration.ofMillis(alerts.getLong("duplicate-window-millis")),
                Duration.ofMillis(alerts.getLong("per-player-cooldown-millis")),
                Duration.ofMillis(alerts.getLong("per-check-cooldown-millis")),
                required(alerts, "concise-format"), colours);
        AnticheatConfiguration.DiscordSettings discordSettings = new AnticheatConfiguration.DiscordSettings(
                discord.getBoolean("discord.enabled"), discord.getBoolean("anticheat.enabled"),
                discord.getBoolean("anticheat.include-experimental"),
                required(discord, "anticheat.channel-id"), severity(discord, "anticheat.minimum-severity"),
                discord.getBoolean("mention-role-enabled"), discord.getString("mention-role-id", ""),
                discord.getInt("delivery.queue-size"), discord.getInt("delivery.maximum-messages-per-minute"),
                required(discord, "feed.host"), discord.getInt("feed.port"), required(discord, "feed.api-key"));
        AnticheatConfiguration.CheckSettings checks = new AnticheatConfiguration.CheckSettings(
                movement.getBoolean("movement-prediction.enabled"), timer.getBoolean("timer.enabled"),
                velocity.getBoolean("velocity.enabled"), movement.getBoolean("invalid-ground.enabled"),
                packet.getBoolean("impossible-packets.enabled"), combat.getBoolean("reach.enabled"),
                interaction.getBoolean("mining.enabled"));
        AnticheatConfiguration.PermissionSettings permissions = new AnticheatConfiguration.PermissionSettings(
                required(root, "permissions.alerts"), required(root, "permissions.verbose"),
                required(root, "permissions.inspect"), required(root, "permissions.replay"),
                required(root, "permissions.admin"));
        AnticheatConfiguration.MessageSettings messageSettings = new AnticheatConfiguration.MessageSettings(
                required(messages, "prefix"), required(messages, "no-permission"),
                required(messages, "alert-format"));
        return new AnticheatConfiguration(root.getBoolean("development-mode"),
                AnticheatConfiguration.Mode.valueOf(required(root, "mode").toUpperCase(java.util.Locale.ROOT)),
                root.getInt("packet-mailbox-capacity"), root.getInt("maximum-drain-per-tick"),
                root.getBoolean("replay-recording"), punishmentEnabled, evidenceSettings, alertSettings,
                discordSettings, checks, permissions, messageSettings);
    }

    private static EvidenceSeverity severity(YamlConfiguration configuration, String path) {
        try {
            return EvidenceSeverity.valueOf(required(configuration, path).toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(path + " must be LOW, MEDIUM, HIGH, or CRITICAL", exception);
        }
    }

    private static String required(YamlConfiguration configuration, String path) {
        String value = configuration.getString(path);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(path + " is required");
        }
        return value;
    }

    private YamlConfiguration load(String path) {
        YamlConfiguration configuration = new YamlConfiguration();
        try {
            configuration.load(new File(plugin.getDataFolder(), path));
            return configuration;
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalArgumentException(path + " could not be parsed", exception);
        }
    }

    private void saveIfMissing(String path) {
        File destination = new File(plugin.getDataFolder(), path);
        if (!destination.isFile()) {
            plugin.saveResource(path, false);
        }
    }

    /**
     * Adds newly introduced keys without replacing administrator values. This keeps upgrades from
     * failing merely because an earlier milestone already created the file.
     */
    private void mergeBundledDefaults(String path) {
        File destination = new File(plugin.getDataFolder(), path);
        try (InputStream stream = plugin.getResource(path)) {
            if (stream == null) {
                throw new IllegalArgumentException("missing bundled resource " + path);
            }
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8));
            YamlConfiguration installed = new YamlConfiguration();
            installed.load(destination);
            installed.addDefaults(defaults);
            installed.options().copyDefaults(true);

            int oldVersion = installed.getInt("config-version", 1);
            int bundledVersion = defaults.getInt("config-version", oldVersion);
            if (oldVersion < 2 && bundledVersion >= 2) {
                migrateMilestoneOne(path, installed, defaults);
            }
            installed.set("config-version", bundledVersion);
            installed.save(destination);
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalArgumentException(path + " could not be upgraded", exception);
        }
    }

    private static void migrateMilestoneOne(String path, YamlConfiguration installed, YamlConfiguration defaults) {
        if ("config.yml".equals(path)) {
            installed.set("replay-recording", true);
        } else if ("alerts.yml".equals(path)) {
            installed.set("enabled", true);
            installed.set("concise-format", defaults.getString("concise-format"));
        } else if ("messages.yml".equals(path)) {
            installed.set("alert-format", defaults.getString("alert-format"));
        }
    }
}
