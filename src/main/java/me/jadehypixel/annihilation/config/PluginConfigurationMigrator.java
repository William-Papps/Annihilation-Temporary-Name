package me.jadehypixel.annihilation.config;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.Map;
import java.util.Objects;

/** Applies narrowly scoped migrations to configuration files created by older plugin builds. */
public final class PluginConfigurationMigrator {
    public static final int CURRENT_VERSION = 12;
    private static final String VERSION_PATH = "config-version";
    private static final String TRANSPORTER_COOLDOWN_PATH =
            "classes.transporter.travel.cooldown-seconds";
    private static final double OLD_TRANSPORTER_DEFAULT_SECONDS = 5.0D;
    private static final double NEW_TRANSPORTER_DEFAULT_SECONDS = 0.4D;
    private static final Map<String, DefaultChange> VERSION_TWO_DEFAULTS = Map.of(
            "classes.acrobat.double-jump.cooldown-seconds", new DefaultChange(10.0D, 8.0D),
            "classes.assassin.leap.cooldown-seconds", new DefaultChange(40.0D, 24.0D),
            "classes.bard.cooldowns.switch-seconds", new DefaultChange(15.0D, 12.0D));
    private static final String ROBIN_HOOD_SPEED_PATH = "classes.robin_hood.steed.movement-speed";
    private static final Map<String, DefaultChange> VERSION_FOUR_DEFAULTS = Map.ofEntries(
            Map.entry("classes.scout.grapple.cooldown-seconds", new DefaultChange(2.5D, 0.2D)),
            Map.entry("classes.robin_hood.steed.maximum-health", new DefaultChange(30.0D, 20.0D)),
            Map.entry("classes.robin_hood.steed.minimum-active-seconds", new DefaultChange(5.0D, 0.0D)),
            Map.entry("classes.wizard.global-cooldown-seconds", new DefaultChange(15.0D, 25.0D)),
            Map.entry("classes.wizard.spells.inferno.cooldown-seconds", new DefaultChange(50.0D, 45.0D)),
            Map.entry("classes.wizard.spells.void-bolt.cooldown-seconds", new DefaultChange(50.0D, 45.0D)),
            Map.entry("classes.wizard.spells.arcane-bolt.cooldown-seconds", new DefaultChange(30.0D, 45.0D)),
            Map.entry("classes.wizard.spells.glacial-nova.cooldown-seconds", new DefaultChange(35.0D, 45.0D)),
            Map.entry("classes.wizard.spells.whirlwind.cooldown-seconds", new DefaultChange(25.0D, 45.0D)));
    private static final Map<String, Double> VERSION_FOUR_ADDITIONS = Map.of(
            "classes.robin_hood.steed.remount-delay-seconds", 2.0D,
            "classes.scorpio.enemy.teleport-delay-seconds", 0.3D);
    private static final Map<String, DefaultChange> VERSION_FIVE_DEFAULTS = Map.of(
            "classes.scout.grapple.physics.vertical-difference-multiplier",
            new DefaultChange(0.12D, 0.04D),
            "classes.scout.grapple.physics.distance-vertical-multiplier",
            new DefaultChange(0.05D, 0.0167D),
            "classes.scout.grapple.physics.vertical-boost",
            new DefaultChange(0.45D, 0.15D));
    private static final Map<String, Double> VERSION_FIVE_ADDITIONS = Map.of(
            "classes.scout.grapple.physics.horizontal-multiplier", 0.28D,
            "classes.scout.grapple.physics.vertical-difference-multiplier", 0.04D,
            "classes.scout.grapple.physics.distance-vertical-multiplier", 0.0167D,
            "classes.scout.grapple.physics.vertical-boost", 0.15D,
            "classes.scout.grapple.physics.momentum-multiplier", 0.5D,
            "classes.scout.grapple.physics.maximum-speed", 2.5D);
    private static final Map<String, DefaultChange> VERSION_SIX_DEFAULTS = Map.of(
            "classes.scout.grapple.physics.horizontal-multiplier",
            new DefaultChange(0.28D, 0.26D));
    private static final Map<String, Double> VERSION_SIX_ADDITIONS = Map.of(
            "classes.scout.grapple.physics.upward-difference-bonus-multiplier", 0.06D);
    private static final Map<String, Object> VERSION_SEVEN_ADDITIONS =
            Map.of(
                    "hosted-games.enabled", true,
                    "hosted-games.maximum-active-global", 10,
                    "hosted-games.maximum-per-player", 1,
                    "hosted-games.creation-cooldown-seconds", 30,
                    "hosted-games.draft-expiry-seconds", 300,
                    "hosted-games.default-visibility", "PUBLIC",
                    "hosted-games.host-reconnect-grace-seconds", 300,
                    "hosted-games.abandonment-grace-seconds", 30);
    private static final Map<String, Object> VERSION_EIGHT_ADDITIONS =
            Map.of(
                    "hosted-games.default-allow-late-joining", true,
                    "hosted-games.nexus-health.minimum", 1,
                    "hosted-games.nexus-health.maximum", 1000,
                    "hosted-games.nexus-health.default", 75,
                    "hosted-games.kit-bans.default-mode", "TEAM_CAPTAINS",
                    "hosted-games.kit-bans.default-bans-per-team", 1,
                    "hosted-games.kit-bans.maximum-bans-per-team", 5);
    private static final Map<String, Object> VERSION_NINE_ADDITIONS =
            Map.of(
                    "hosted-games.modifiers.double-nexus-damage-phase-5.enabled-in-creator", true,
                    "hosted-games.modifiers.double-nexus-damage-phase-5.multiplier", 2.0D,
                    "hosted-games.modifiers.phase-5-nexus-bleed.enabled-in-creator", true,
                    "hosted-games.modifiers.phase-5-nexus-bleed.interval-seconds", 120,
                    "hosted-games.modifiers.phase-5-nexus-bleed.damage", 1);
    private static final Map<String, Object> VERSION_TEN_ADDITIONS =
            Map.ofEntries(
                    Map.entry("scoreboard.enabled", true),
                    Map.entry("scoreboard.main-lobby.show-current-games", true),
                    Map.entry("scoreboard.main-lobby.maximum-game-lines", 8),
                    Map.entry("scoreboard.main-lobby.show-voting", true),
                    Map.entry("scoreboard.main-lobby.show-hosted-count", false),
                    Map.entry("scoreboard.game.show-map", true),
                    Map.entry("scoreboard.game.show-phase", true),
                    Map.entry("scoreboard.game.show-nexus-health", true),
                    Map.entry("scoreboard.game.show-boss-from-phase", 4),
                    Map.entry("scoreboard.boss.show-live-boss-name", true),
                    Map.entry("scoreboard.boss.show-next-spawn-timer", true),
                    Map.entry("scoreboard.boss.timer-format", "MM:SS"));

    private PluginConfigurationMigrator() {
    }

    /**
     * Mutates the supplied configuration when an older bundled default needs migration.
     * Explicit non-default values are preserved.
     *
     * @return {@code true} when the caller must save the configuration
     */
    public static boolean migrate(FileConfiguration configuration) {
        FileConfiguration checked = Objects.requireNonNull(configuration, "configuration");
        int version = checked.getInt(VERSION_PATH, 0);
        if (version >= CURRENT_VERSION) {
            return false;
        }

        Object cooldown = checked.get(TRANSPORTER_COOLDOWN_PATH);
        if (cooldown instanceof Number number
                && Double.compare(number.doubleValue(), OLD_TRANSPORTER_DEFAULT_SECONDS) == 0) {
            checked.set(TRANSPORTER_COOLDOWN_PATH, NEW_TRANSPORTER_DEFAULT_SECONDS);
        }
        if (version < 2) {
            VERSION_TWO_DEFAULTS.forEach((path, change) -> {
                Object value = checked.get(path);
                if (value instanceof Number number
                        && Double.compare(number.doubleValue(), change.oldValue()) == 0) {
                    checked.set(path, change.newValue());
                }
            });
        }
        if (version < 3) {
            Object speed = checked.get(ROBIN_HOOD_SPEED_PATH);
            if (speed instanceof Number number
                    && Double.compare(number.doubleValue(), 0.3375D) == 0) {
                checked.set(ROBIN_HOOD_SPEED_PATH, 0.20D);
            }
        }
        if (version < 4) {
            VERSION_FOUR_DEFAULTS.forEach((path, change) -> {
                Object value = checked.get(path);
                if (value instanceof Number number
                        && Double.compare(number.doubleValue(), change.oldValue()) == 0) {
                    checked.set(path, change.newValue());
                }
            });
            VERSION_FOUR_ADDITIONS.forEach((path, value) -> {
                if (!checked.contains(path, true)) {
                    checked.set(path, value);
                }
            });
        }
        if (version < 5) {
            VERSION_FIVE_DEFAULTS.forEach((path, change) -> {
                Object value = checked.get(path);
                if (value instanceof Number number
                        && Double.compare(number.doubleValue(), change.oldValue()) == 0) {
                    checked.set(path, change.newValue());
                }
            });
            VERSION_FIVE_ADDITIONS.forEach((path, value) -> {
                if (!checked.contains(path, true)) {
                    checked.set(path, value);
                }
            });
        }
        if (version < 6) {
            VERSION_SIX_DEFAULTS.forEach((path, change) -> {
                Object value = checked.get(path);
                if (value instanceof Number number
                        && Double.compare(number.doubleValue(), change.oldValue()) == 0) {
                    checked.set(path, change.newValue());
                }
            });
            VERSION_SIX_ADDITIONS.forEach((path, value) -> {
                if (!checked.contains(path, true)) {
                    checked.set(path, value);
                }
            });
        }
        if (version < 7) {
            VERSION_SEVEN_ADDITIONS.forEach((path, value) -> {
                if (!checked.contains(path, true)) {
                    checked.set(path, value);
                }
            });
        }
        if (version < 8) {
            VERSION_EIGHT_ADDITIONS.forEach((path, value) -> {
                if (!checked.contains(path, true)) {
                    checked.set(path, value);
                }
            });
        }
        if (version < 9) {
            VERSION_NINE_ADDITIONS.forEach((path, value) -> {
                if (!checked.contains(path, true)) {
                    checked.set(path, value);
                }
            });
        }
        if (version < 10) {
            VERSION_TEN_ADDITIONS.forEach((path, value) -> {
                if (!checked.contains(path, true)) {
                    checked.set(path, value);
                }
            });
            if ("play.example.net".equals(
                    checked.getString("server.display-address"))) {
                checked.set(
                        "server.display-address",
                        "play.anniheaven.net");
            }
        }
        if (version < 11) {
            Object spawnProtection =
                    checked.get("public-games.spawn-protection-seconds");
            if (spawnProtection instanceof Number number
                    && Double.compare(number.doubleValue(), 5.0D) == 0) {
                checked.set("public-games.spawn-protection-seconds", 4);
            }
            if (!checked.contains("farming.extra-growth-chance", true)) {
                checked.set("farming.extra-growth-chance", 0.50D);
            }
            if (!checked.contains("farming.accelerated-crops", true)) {
                checked.set(
                        "farming.accelerated-crops",
                        java.util.List.of(
                                "WHEAT",
                                "CARROTS",
                                "POTATOES",
                                "BEETROOTS"));
            }
            migrateScoutPhysicsModel(checked);
        }
        if (version < 12) {
            if (!checked.contains("farming.growth-multiplier", true)) {
                checked.set("farming.growth-multiplier", 3);
            }
            checked.set("farming.extra-growth-chance", null);
            migrateDefault(
                    checked,
                    "classes.scout.grapple.physics.vertical-base-pull",
                    0.15D,
                    0.32D);
            migrateDefault(
                    checked,
                    "classes.scout.grapple.physics.positive-height-scaling",
                    0.12D,
                    0.18D);
            migrateDefault(
                    checked,
                    "classes.scout.grapple.physics.maximum-upward-speed",
                    1.5D,
                    2.1D);
            if (!checked.contains(
                    "classes.archer.poison.effect-duration-seconds",
                    true)) {
                checked.set(
                        "classes.archer.poison.effect-duration-seconds",
                        10);
            }
            checked.set(
                    "classes.neptune.swimming",
                    null);
        }
        checked.set(VERSION_PATH, CURRENT_VERSION);
        return true;
    }

    private static void migrateDefault(
            FileConfiguration configuration,
            String path,
            double oldDefault,
            double newDefault
    ) {
        Object value = configuration.get(path);
        if (value instanceof Number number
                && Double.compare(number.doubleValue(), oldDefault) == 0) {
            configuration.set(path, newDefault);
        }
    }

    private static void migrateScoutPhysicsModel(FileConfiguration configuration) {
        String prefix = "classes.scout.grapple.physics.";
        String oldHorizontal = prefix + "horizontal-multiplier";
        String oldVerticalDifference = prefix + "vertical-difference-multiplier";
        String oldDistanceVertical = prefix + "distance-vertical-multiplier";
        String oldVerticalBoost = prefix + "vertical-boost";
        String oldUpwardBonus = prefix + "upward-difference-bonus-multiplier";
        String oldMaximumSpeed = prefix + "maximum-speed";
        boolean hasLegacyModel = configuration.contains(oldHorizontal, true)
                || configuration.contains(oldVerticalDifference, true)
                || configuration.contains(oldDistanceVertical, true)
                || configuration.contains(oldVerticalBoost, true)
                || configuration.contains(oldUpwardBonus, true)
                || configuration.contains(oldMaximumSpeed, true);
        if (!hasLegacyModel) {
            return;
        }

        double oldHorizontalValue = configuration.getDouble(oldHorizontal, 0.26D);
        double oldVerticalDifferenceValue =
                configuration.getDouble(oldVerticalDifference, 0.04D);
        double oldVerticalBoostValue = configuration.getDouble(oldVerticalBoost, 0.15D);
        double oldUpwardBonusValue = configuration.getDouble(oldUpwardBonus, 0.06D);
        double oldMaximumSpeedValue = configuration.getDouble(oldMaximumSpeed, 2.5D);

        setIfMissing(
                configuration,
                prefix + "horizontal-base-pull",
                Double.compare(oldHorizontalValue, 0.26D) == 0
                        ? 0.25D : oldHorizontalValue);
        setIfMissing(configuration, prefix + "horizontal-distance-scaling", 0.16D);
        setIfMissing(
                configuration,
                prefix + "vertical-base-pull",
                oldVerticalBoostValue);
        setIfMissing(
                configuration,
                prefix + "positive-height-scaling",
                Double.compare(oldVerticalDifferenceValue, 0.04D) == 0
                        && Double.compare(oldUpwardBonusValue, 0.06D) == 0
                        ? 0.12D
                        : oldVerticalDifferenceValue + oldUpwardBonusValue);
        setIfMissing(configuration, prefix + "negative-height-scaling", 0.05D);
        setIfMissing(
                configuration,
                prefix + "momentum-multiplier",
                configuration.getDouble(prefix + "momentum-multiplier", 0.5D));
        boolean oldMaximumWasDefault =
                Double.compare(oldMaximumSpeedValue, 2.5D) == 0;
        setIfMissing(
                configuration,
                prefix + "maximum-horizontal-speed",
                oldMaximumWasDefault ? 2.0D : oldMaximumSpeedValue);
        setIfMissing(
                configuration,
                prefix + "maximum-upward-speed",
                oldMaximumWasDefault ? 1.5D : oldMaximumSpeedValue);
        setIfMissing(configuration, prefix + "maximum-downward-speed", 0.6D);

        configuration.set(oldHorizontal, null);
        configuration.set(oldVerticalDifference, null);
        configuration.set(oldDistanceVertical, null);
        configuration.set(oldVerticalBoost, null);
        configuration.set(oldUpwardBonus, null);
        configuration.set(oldMaximumSpeed, null);
    }

    private static void setIfMissing(
            FileConfiguration configuration,
            String path,
            double value
    ) {
        if (!configuration.contains(path, true)) {
            configuration.set(path, value);
        }
    }

    private record DefaultChange(double oldValue, double newValue) {
    }
}
