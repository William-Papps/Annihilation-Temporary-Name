package me.jadehypixel.annihilation.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginConfigurationMigratorTest {
    private static final String COOLDOWN = "classes.transporter.travel.cooldown-seconds";

    @Test
    void migratesThePreviousBundledTransporterDefault() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set(COOLDOWN, 5);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));
        assertEquals(PluginConfigurationMigrator.CURRENT_VERSION,
                configuration.getInt("config-version"));
        assertEquals(0.4D, configuration.getDouble(COOLDOWN), 0.0D);
    }

    @Test
    void preservesAnExplicitNonDefaultCooldown() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set(COOLDOWN, 1.25D);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));
        assertEquals(1.25D, configuration.getDouble(COOLDOWN), 0.0D);
    }

    @Test
    void currentConfigurationsDoNotNeedSavingAgain() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", PluginConfigurationMigrator.CURRENT_VERSION);
        configuration.set(COOLDOWN, 0.4D);

        assertFalse(PluginConfigurationMigrator.migrate(configuration));
        assertEquals(0.4D, configuration.getDouble(COOLDOWN), 0.0D);
    }

    @Test
    void versionFourMigratesOnlyPreviousGameplayDefaultsAndAddsNewTimingKeys() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 3);
        configuration.set("classes.scout.grapple.cooldown-seconds", 2.5D);
        configuration.set("classes.robin_hood.steed.maximum-health", 30.0D);
        configuration.set("classes.robin_hood.steed.minimum-active-seconds", 5.0D);
        configuration.set("classes.wizard.global-cooldown-seconds", 15.0D);
        configuration.set("classes.wizard.spells.inferno.cooldown-seconds", 50.0D);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertEquals(0.2D, configuration.getDouble("classes.scout.grapple.cooldown-seconds"));
        assertEquals(20.0D, configuration.getDouble("classes.robin_hood.steed.maximum-health"));
        assertEquals(0.0D, configuration.getDouble("classes.robin_hood.steed.minimum-active-seconds"));
        assertEquals(2.0D, configuration.getDouble("classes.robin_hood.steed.remount-delay-seconds"));
        assertEquals(0.3D, configuration.getDouble("classes.scorpio.enemy.teleport-delay-seconds"));
        assertEquals(25.0D, configuration.getDouble("classes.wizard.global-cooldown-seconds"));
        assertEquals(45.0D, configuration.getDouble("classes.wizard.spells.inferno.cooldown-seconds"));
    }

    @Test
    void versionFourPreservesCustomGameplayTimings() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 3);
        configuration.set("classes.scout.grapple.cooldown-seconds", 1.25D);
        configuration.set("classes.robin_hood.steed.maximum-health", 24.0D);
        configuration.set("classes.wizard.global-cooldown-seconds", 18.0D);
        configuration.set("classes.robin_hood.steed.remount-delay-seconds", 3.0D);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertEquals(1.25D, configuration.getDouble("classes.scout.grapple.cooldown-seconds"));
        assertEquals(24.0D, configuration.getDouble("classes.robin_hood.steed.maximum-health"));
        assertEquals(18.0D, configuration.getDouble("classes.wizard.global-cooldown-seconds"));
        assertEquals(3.0D, configuration.getDouble("classes.robin_hood.steed.remount-delay-seconds"));
    }

    @Test
    void versionFiveAddsTheLowerScoutVerticalProfile() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 4);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertEquals(0.32D, configuration.getDouble(
                "classes.scout.grapple.physics.vertical-base-pull"));
        assertEquals(0.18D, configuration.getDouble(
                "classes.scout.grapple.physics.positive-height-scaling"));
        assertEquals(0.16D, configuration.getDouble(
                "classes.scout.grapple.physics.horizontal-distance-scaling"));
    }

    @Test
    void versionFiveMigratesOldDefaultsButPreservesCustomScoutPhysics() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 4);
        configuration.set(
                "classes.scout.grapple.physics.vertical-difference-multiplier", 0.12D);
        configuration.set(
                "classes.scout.grapple.physics.distance-vertical-multiplier", 0.025D);
        configuration.set("classes.scout.grapple.physics.vertical-boost", 0.45D);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertEquals(0.32D, configuration.getDouble(
                "classes.scout.grapple.physics.vertical-base-pull"));
        assertEquals(0.18D, configuration.getDouble(
                "classes.scout.grapple.physics.positive-height-scaling"));
        assertFalse(configuration.contains(
                "classes.scout.grapple.physics.distance-vertical-multiplier",
                true));
    }

    @Test
    void versionSixAddsUpwardLiftAndSlightlyReducesTheOldHorizontalDefault() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 5);
        configuration.set(
                "classes.scout.grapple.physics.horizontal-multiplier", 0.28D);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertEquals(0.25D, configuration.getDouble(
                "classes.scout.grapple.physics.horizontal-base-pull"));
        assertEquals(0.18D, configuration.getDouble(
                "classes.scout.grapple.physics.positive-height-scaling"));
    }

    @Test
    void versionSixPreservesCustomHorizontalAndUpwardScoutPhysics() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 5);
        configuration.set(
                "classes.scout.grapple.physics.horizontal-multiplier", 0.24D);
        configuration.set(
                "classes.scout.grapple.physics.upward-difference-bonus-multiplier", 0.08D);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertEquals(0.24D, configuration.getDouble(
                "classes.scout.grapple.physics.horizontal-base-pull"));
        assertEquals(0.18D, configuration.getDouble(
                "classes.scout.grapple.physics.positive-height-scaling"));
    }

    @Test
    void versionSevenAddsHostedGameLifecycleDefaults() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 6);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertTrue(configuration.getBoolean("hosted-games.enabled"));
        assertEquals(10, configuration.getInt(
                "hosted-games.maximum-active-global"));
        assertEquals(1, configuration.getInt(
                "hosted-games.maximum-per-player"));
        assertEquals("PUBLIC", configuration.getString(
                "hosted-games.default-visibility"));
        assertEquals(300, configuration.getInt(
                "hosted-games.host-reconnect-grace-seconds"));
    }

    @Test
    void versionSevenPreservesExplicitHostedGameLimits() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 6);
        configuration.set(
                "hosted-games.maximum-active-global", 4);
        configuration.set(
                "hosted-games.default-visibility", "WHITELISTED");

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertEquals(4, configuration.getInt(
                "hosted-games.maximum-active-global"));
        assertEquals("WHITELISTED", configuration.getString(
                "hosted-games.default-visibility"));
    }

    @Test
    void versionEightAddsHostedRuleDefaults() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 7);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertTrue(configuration.getBoolean(
                "hosted-games.default-allow-late-joining"));
        assertEquals(1, configuration.getInt(
                "hosted-games.nexus-health.minimum"));
        assertEquals(1000, configuration.getInt(
                "hosted-games.nexus-health.maximum"));
        assertEquals(75, configuration.getInt(
                "hosted-games.nexus-health.default"));
        assertEquals("TEAM_CAPTAINS", configuration.getString(
                "hosted-games.kit-bans.default-mode"));
        assertEquals(1, configuration.getInt(
                "hosted-games.kit-bans.default-bans-per-team"));
        assertEquals(5, configuration.getInt(
                "hosted-games.kit-bans.maximum-bans-per-team"));
    }

    @Test
    void versionEightPreservesExplicitHostedRules() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 7);
        configuration.set(
                "hosted-games.nexus-health.default", 100);
        configuration.set(
                "hosted-games.kit-bans.default-mode", "NONE");

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertEquals(100, configuration.getInt(
                "hosted-games.nexus-health.default"));
        assertEquals("NONE", configuration.getString(
                "hosted-games.kit-bans.default-mode"));
    }

    @Test
    void versionNineAddsHostedModifierTuning() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 8);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertTrue(configuration.getBoolean(
                "hosted-games.modifiers.double-nexus-damage-phase-5"
                        + ".enabled-in-creator"));
        assertEquals(2.0D, configuration.getDouble(
                "hosted-games.modifiers.double-nexus-damage-phase-5"
                        + ".multiplier"));
        assertTrue(configuration.getBoolean(
                "hosted-games.modifiers.phase-5-nexus-bleed"
                        + ".enabled-in-creator"));
        assertEquals(120, configuration.getInt(
                "hosted-games.modifiers.phase-5-nexus-bleed"
                        + ".interval-seconds"));
        assertEquals(1, configuration.getInt(
                "hosted-games.modifiers.phase-5-nexus-bleed.damage"));
    }

    @Test
    void versionNinePreservesExplicitHostedModifierTuning() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 8);
        configuration.set(
                "hosted-games.modifiers.double-nexus-damage-phase-5"
                        + ".multiplier", 3.0D);
        configuration.set(
                "hosted-games.modifiers.phase-5-nexus-bleed.damage", 2);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertEquals(3.0D, configuration.getDouble(
                "hosted-games.modifiers.double-nexus-damage-phase-5"
                        + ".multiplier"));
        assertEquals(2, configuration.getInt(
                "hosted-games.modifiers.phase-5-nexus-bleed.damage"));
    }

    @Test
    void versionTenAddsSidebarDefaultsAndMigratesPlaceholderAddress() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 9);
        configuration.set("server.display-address", "play.example.net");

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertTrue(configuration.getBoolean("scoreboard.enabled"));
        assertEquals(8, configuration.getInt(
                "scoreboard.main-lobby.maximum-game-lines"));
        assertEquals("MM:SS", configuration.getString(
                "scoreboard.boss.timer-format"));
        assertEquals("play.anniheaven.net", configuration.getString(
                "server.display-address"));
    }

    @Test
    void versionTenPreservesExplicitSidebarAndAddressValues() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 9);
        configuration.set("scoreboard.enabled", false);
        configuration.set("server.display-address", "play.custom.example");

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertFalse(configuration.getBoolean("scoreboard.enabled"));
        assertEquals("play.custom.example", configuration.getString(
                "server.display-address"));
    }

    @Test
    void versionElevenMigratesLegacyScoutPhysicsToSeparateClamps() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 10);
        configuration.set("public-games.spawn-protection-seconds", 5);
        String prefix = "classes.scout.grapple.physics.";
        configuration.set(prefix + "horizontal-multiplier", 0.26D);
        configuration.set(prefix + "vertical-difference-multiplier", 0.04D);
        configuration.set(prefix + "distance-vertical-multiplier", 0.0167D);
        configuration.set(prefix + "vertical-boost", 0.15D);
        configuration.set(prefix + "upward-difference-bonus-multiplier", 0.06D);
        configuration.set(prefix + "momentum-multiplier", 0.5D);
        configuration.set(prefix + "maximum-speed", 2.5D);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertEquals(0.25D, configuration.getDouble(
                prefix + "horizontal-base-pull"));
        assertEquals(0.16D, configuration.getDouble(
                prefix + "horizontal-distance-scaling"));
        assertEquals(0.18D, configuration.getDouble(
                prefix + "positive-height-scaling"));
        assertEquals(2.0D, configuration.getDouble(
                prefix + "maximum-horizontal-speed"));
        assertEquals(2.1D, configuration.getDouble(
                prefix + "maximum-upward-speed"));
        assertEquals(0.6D, configuration.getDouble(
                prefix + "maximum-downward-speed"));
        assertEquals(4, configuration.getInt(
                "public-games.spawn-protection-seconds"));
        assertEquals(3, configuration.getInt(
                "farming.growth-multiplier"));
        assertFalse(configuration.contains(
                "farming.extra-growth-chance", true));
        assertEquals(
                java.util.List.of(
                        "WHEAT",
                        "CARROTS",
                        "POTATOES",
                        "BEETROOTS"),
                configuration.getStringList("farming.accelerated-crops"));
        assertFalse(configuration.contains(
                prefix + "horizontal-multiplier", true));
        assertFalse(configuration.contains(prefix + "maximum-speed", true));
    }

    @Test
    void versionTwelvePreservesExplicitScoutPhysics() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("config-version", 11);
        configuration.set(
                "classes.scout.grapple.physics.vertical-base-pull",
                0.41D);
        configuration.set(
                "classes.scout.grapple.physics.positive-height-scaling",
                0.23D);
        configuration.set(
                "classes.scout.grapple.physics.maximum-upward-speed",
                2.7D);

        assertTrue(PluginConfigurationMigrator.migrate(configuration));

        assertEquals(0.41D, configuration.getDouble(
                "classes.scout.grapple.physics.vertical-base-pull"));
        assertEquals(0.23D, configuration.getDouble(
                "classes.scout.grapple.physics.positive-height-scaling"));
        assertEquals(2.7D, configuration.getDouble(
                "classes.scout.grapple.physics.maximum-upward-speed"));
        assertEquals(3, configuration.getInt(
                "farming.growth-multiplier"));
    }
}
