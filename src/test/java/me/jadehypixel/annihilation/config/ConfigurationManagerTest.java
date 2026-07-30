package me.jadehypixel.annihilation.config;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigurationManagerTest {
    @TempDir
    Path directory;

    @BeforeAll
    static void startBukkitRegistry() {
        MockBukkit.mock();
    }

    @AfterAll
    static void stopBukkitRegistry() {
        MockBukkit.unmock();
    }

    @Test
    void extractsAndLoadsTheCompleteStandardBundle() {
        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());

        ConfigurationReloadResult result = manager.initialize();

        assertTrue(result.successful(), () -> result.problems().toString());
        assertEquals(1L, manager.active().revision());
        assertEquals(ConfigurationCatalog.standardFiles().size(), manager.active().documents().size());
        assertEquals("Siege 1v1",
                manager.active().require("maps/siege-1v1.yml").text("display-name"));
        assertTrue(Files.isRegularFile(directory.resolve("classes/wizard.yml")));
        assertTrue(Files.isRegularFile(directory.resolve("menus/team-selector.yml")));
    }

    @Test
    void invalidReloadRetainsLastKnownGoodSnapshot() throws Exception {
        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        assertTrue(manager.initialize().successful());
        ConfigurationSnapshot original = manager.active();
        Files.writeString(directory.resolve("messages.yml"),
                "config-version: 1\nprefix: 5\n", StandardCharsets.UTF_8);

        ConfigurationReloadResult result = manager.reload();

        assertFalse(result.successful());
        assertEquals(1L, result.activeRevision());
        assertEquals(original, manager.active());
        assertTrue(result.problems().stream().anyMatch(problem ->
                problem.file().equals("messages.yml")
                        && problem.path().equals("prefix")
                        && problem.severity() == ConfigurationProblem.Severity.ERROR));
    }

    @Test
    void validReloadAtomicallyPublishesNewRevisionAndCategory() throws Exception {
        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        assertTrue(manager.initialize().successful());
        Files.writeString(directory.resolve("messages.yml"),
                "config-version: 1\nprefix: '<green>Custom</green> '\n", StandardCharsets.UTF_8);

        ConfigurationReloadResult result = manager.reload();

        assertTrue(result.successful(), () -> result.problems().toString());
        assertEquals(2L, result.activeRevision());
        assertEquals(Set.of(ReloadCategory.LIVE), result.changedCategories());
        assertEquals("<green>Custom</green> ", manager.active().require("messages.yml").text("prefix"));
    }

    @Test
    void discoversAndValidatesOperatorPublishedMapDefinitions()
            throws Exception {
        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        assertTrue(manager.initialize().successful());
        Path customMap = directory.resolve("maps/custom.yml");
        String custom = Files.readString(
                        directory.resolve("maps/siege-1v1.yml"),
                        StandardCharsets.UTF_8)
                .replace("id: siege-1v1", "id: custom")
                .replace("display-name: Siege 1v1", "display-name: Custom")
                .replace("name: annihilation_siege_1v1",
                        "name: annihilation_custom")
                .replace("template: maps/siege-1v1.zip",
                        "template: map-templates/custom.zip");
        Files.writeString(customMap, custom, StandardCharsets.UTF_8);
        Path registry = directory.resolve("maps.yml");
        Files.writeString(
                registry,
                Files.readString(registry, StandardCharsets.UTF_8)
                        + "\n  custom:\n"
                        + "    enabled: true\n"
                        + "    file: maps/custom.yml\n"
                        + "    vote-icon: minecraft:filled_map\n",
                StandardCharsets.UTF_8);

        ConfigurationReloadResult result = manager.reload();

        assertTrue(result.successful(), () -> result.problems().toString());
        assertEquals(
                "Custom",
                manager.active().require("maps/custom.yml")
                        .text("display-name"));
        assertTrue(result.changedCategories().contains(ReloadCategory.RESTART));
    }

    @Test
    void validatorFailureRejectsWholeCandidate() throws Exception {
        ConfigurationFileSpec file = new ConfigurationFileSpec("messages.yml", 1, ReloadCategory.LIVE);
        ConfigurationValidator validator = (snapshot, problems) -> {
            if (snapshot.require("messages.yml").text("prefix").contains("forbidden")) {
                problems.add(ConfigurationProblem.error("messages.yml", "prefix", "Forbidden test value"));
            }
        };
        ConfigurationManager manager = new ConfigurationManager(
                directory,
                getClass().getClassLoader(),
                Logger.getAnonymousLogger(),
                List.of(file),
                List.of(validator),
                Clock.fixed(Instant.parse("2026-07-15T00:00:00Z"), ZoneOffset.UTC));
        assertTrue(manager.initialize().successful());
        Files.writeString(directory.resolve("messages.yml"),
                "config-version: 1\nprefix: forbidden\n", StandardCharsets.UTF_8);

        ConfigurationReloadResult result = manager.reload();

        assertFalse(result.successful());
        assertEquals(1L, manager.active().revision());
        assertTrue(result.problems().stream().anyMatch(problem ->
                problem.message().equals("Forbidden test value")));
    }

    @Test
    void migratesCustomizedLegacyClassValuesAfterCreatingBackup() throws Exception {
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("config.yml"), """
                config-version: 6
                classes:
                  scout:
                    grapple:
                      cooldown-seconds: 1.75
                """, StandardCharsets.UTF_8);
        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());

        ConfigurationReloadResult result = manager.initialize();

        assertTrue(result.successful(), () -> result.problems().toString());
        assertEquals(1.75D, manager.active().require("classes/scout.yml")
                .decimal("mechanics.grapple.cooldown-seconds"));
        assertTrue(Files.isRegularFile(directory.resolve(".configuration-bundle-version")));
        try (var backups = Files.walk(directory.resolve("backups"))) {
            assertTrue(backups.anyMatch(path -> path.endsWith("config.yml")));
        }
    }

    @Test
    void migratesTheBundledCoastalSelectionToSiegeOneVsOne() throws Exception {
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("config.yml"), "config-version: 6\n",
                StandardCharsets.UTF_8);
        Files.writeString(directory.resolve(".configuration-bundle-version"), "1\n",
                StandardCharsets.UTF_8);
        Files.writeString(directory.resolve("maps.yml"), """
                config-version: 1
                default-map: coastal
                maps:
                  coastal:
                    enabled: true
                    file: maps/coastal.yml
                    vote-icon: minecraft:filled_map
                """, StandardCharsets.UTF_8);
        Files.writeString(directory.resolve("lobby.yml"), """
                config-version: 1
                map-voting:
                  enabled: true
                  default-map: coastal
                """, StandardCharsets.UTF_8);

        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        ConfigurationReloadResult result = manager.initialize();

        assertTrue(result.successful(), () -> result.problems().toString());
        assertEquals("siege-1v1", manager.active().require("maps.yml").text("default-map"));
        assertEquals("maps/siege-1v1.yml",
                manager.active().require("maps.yml").text("maps.siege-1v1.file"));
        assertEquals("siege-1v1",
                manager.active().require("lobby.yml").text("map-voting.default-map"));
        assertTrue(Files.isRegularFile(directory.resolve("maps/siege-1v1.yml")));
        assertTrue(Files.readString(directory.resolve(".configuration-bundle-version"))
                .trim().equals(Integer.toString(
                        ConfigurationBundleMigrator.CURRENT_BUNDLE_VERSION)));
    }

    @Test
    void migratesDefaultBossPortalListToTwoEntrances() throws Exception {
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("config.yml"), "config-version: 6\n",
                StandardCharsets.UTF_8);
        Files.writeString(directory.resolve(".configuration-bundle-version"), "3\n",
                StandardCharsets.UTF_8);
        Files.writeString(directory.resolve("gameplay.yml"), """
                config-version: 1
                boss-system:
                  enabled: true
                  activation-phase: 4
                  cooldown-seconds: 300
                  return-delay-seconds: 10
                  star-despawn-seconds: 180
                  stash-expiry-seconds: 180
                  portal-teleport-cooldown-seconds: 2
                  removal-recovery-seconds: 30
                  prevent-consecutive-duplicate: true
                  boss-world: annihilation_boss
                  auto-create-test-world: false
                  enabled-portal-ids:
                    - central
                  enabled-bosses:
                    the_wither:
                      enabled: true
                      weight: 1
                      placeholder-entity: WITHER
                      max-health: 600.0
                    celariel:
                      enabled: true
                      weight: 1
                      placeholder-entity: IRON_GOLEM
                      max-health: 500.0
                    firwen:
                      enabled: true
                      weight: 1
                      placeholder-entity: IRON_GOLEM
                      max-health: 500.0
                """, StandardCharsets.UTF_8);

        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        ConfigurationReloadResult result = manager.initialize();

        assertTrue(result.successful(), () -> result.problems().toString());
        assertEquals(
                List.of("central", "secondary"),
                manager.active().require("gameplay.yml")
                        .list("boss-system.enabled-portal-ids"));
    }

    @Test
    void migratesTeamSelectionToTheTwoPlayerQueueWindow() throws Exception {
        ConfigurationManager initial = new ConfigurationManager(
                directory, getClass().getClassLoader(),
                Logger.getAnonymousLogger());
        assertTrue(initial.initialize().successful());
        Files.writeString(
                directory.resolve(".configuration-bundle-version"),
                "4\n",
                StandardCharsets.UTF_8);
        Path teamsPath = directory.resolve("teams.yml");
        String teams = Files.readString(teamsPath, StandardCharsets.UTF_8)
                .replace(
                        "maximum-size-difference: 2",
                        "maximum-size-difference: 1");
        Files.writeString(teamsPath, teams, StandardCharsets.UTF_8);
        Path lobbyPath = directory.resolve("lobby.yml");
        String lobby = Files.readString(lobbyPath, StandardCharsets.UTF_8)
                .replace("queue:\n  enabled: true",
                        "queue:\n  enabled: false");
        Files.writeString(lobbyPath, lobby, StandardCharsets.UTF_8);

        ConfigurationManager migrated = new ConfigurationManager(
                directory, getClass().getClassLoader(),
                Logger.getAnonymousLogger());
        ConfigurationReloadResult result = migrated.initialize();

        assertTrue(result.successful(), () -> result.problems().toString());
        assertEquals(
                2,
                migrated.active().require("teams.yml")
                        .integer("balance.maximum-size-difference"));
        assertTrue(migrated.active().require("lobby.yml")
                .bool("queue.enabled"));
    }

    @Test
    void movesPreviouslyGeneratedScoutPhysicsBackToTheRootCompatibilitySource()
            throws Exception {
        ConfigurationManager initial = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        assertTrue(initial.initialize().successful());
        Files.writeString(directory.resolve(".configuration-bundle-version"), "2\n",
                StandardCharsets.UTF_8);
        Path scout = directory.resolve("classes/scout.yml");
        String staleScout = Files.readString(scout, StandardCharsets.UTF_8)
                .replace("    durability-loss-chance: 0.25",
                        "    durability-loss-chance: 0.25\n"
                                + "    physics:\n"
                                + "      horizontal-multiplier: 0.28\n"
                                + "      vertical-difference-multiplier: 0.12\n"
                                + "      distance-vertical-multiplier: 0.05\n"
                                + "      vertical-boost: 0.45\n"
                                + "      momentum-multiplier: 0.5\n"
                                + "      maximum-speed: 2.5");
        Files.writeString(scout, staleScout, StandardCharsets.UTF_8);

        ConfigurationManager migrated = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        ConfigurationReloadResult result = migrated.initialize();

        assertTrue(result.successful(), () -> result.problems().toString());
        ConfigurationDocument root = migrated.active().require("config.yml");
        assertEquals(0.25D, root.decimal(
                "classes.scout.grapple.physics.horizontal-base-pull"));
        assertEquals(0.16D, root.decimal(
                "classes.scout.grapple.physics.horizontal-distance-scaling"));
        assertEquals(0.15D, root.decimal(
                "classes.scout.grapple.physics.vertical-base-pull"));
        assertEquals(0.12D, root.decimal(
                "classes.scout.grapple.physics.positive-height-scaling"));
        assertEquals(0.05D, root.decimal(
                "classes.scout.grapple.physics.negative-height-scaling"));
        assertEquals(2.0D, root.decimal(
                "classes.scout.grapple.physics.maximum-horizontal-speed"));
        assertEquals(1.5D, root.decimal(
                "classes.scout.grapple.physics.maximum-upward-speed"));
        assertEquals(0.6D, root.decimal(
                "classes.scout.grapple.physics.maximum-downward-speed"));
        ConfigurationDocument scoutDocument =
                migrated.active().require("classes/scout.yml");
        assertEquals(0.25D, scoutDocument.decimal(
                "mechanics.grapple.physics.horizontal-base-pull"));
        assertFalse(scoutDocument.value(
                "mechanics.grapple.physics.horizontal-multiplier").isPresent());
        assertFalse(result.problems().stream().anyMatch(problem ->
                problem.file().equals("classes/scout.yml")
                        && problem.path().contains("physics")));
    }

    @Test
    void migratesPreviouslyExtractedKitDefaultsWithoutOverwritingCustomValues()
            throws Exception {
        ConfigurationManager initial = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        assertTrue(initial.initialize().successful());
        Files.writeString(
                directory.resolve(".configuration-bundle-version"),
                "7\n",
                StandardCharsets.UTF_8);

        Path ninjaPath = directory.resolve("classes/ninja.yml");
        Files.writeString(
                ninjaPath,
                Files.readString(ninjaPath, StandardCharsets.UTF_8)
                        .replace("damage: 2.0", "damage: 1.0")
                        + System.lineSeparator()
                        + "  ascension: {toggle-lock-seconds: 5, jump-boost-level: 2}"
                        + System.lineSeparator(),
                StandardCharsets.UTF_8);
        Path lumberjackPath = directory.resolve("classes/lumberjack.yml");
        Files.writeString(
                lumberjackPath,
                Files.readString(lumberjackPath, StandardCharsets.UTF_8)
                        .replace("wood-gold: 2", "wood-gold: 4")
                        .replace("stone: 3", "stone: 6"),
                StandardCharsets.UTF_8);

        ConfigurationManager migrated = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        ConfigurationReloadResult result = migrated.initialize();

        assertTrue(result.successful(), () -> result.problems().toString());
        assertEquals(2.0D, migrated.active().require("classes/ninja.yml")
                .decimal("mechanics.shuriken.damage"));
        assertFalse(migrated.active().require("classes/ninja.yml")
                .value("mechanics.ascension").isPresent());
        assertEquals(4, migrated.active().require("classes/lumberjack.yml")
                .integer("mechanics.brute-force.armor-damage.wood-gold"));
        assertEquals(3, migrated.active().require("classes/lumberjack.yml")
                .integer("mechanics.brute-force.armor-damage.stone"));
    }

    @Test
    void typedClassValidationRejectsOutOfRangeMechanics() throws Exception {
        ConfigurationManager manager = new ConfigurationManager(
                directory, getClass().getClassLoader(), Logger.getAnonymousLogger());
        assertTrue(manager.initialize().successful());
        Path scout = directory.resolve("classes/scout.yml");
        String invalid = Files.readString(scout, StandardCharsets.UTF_8)
                .replace("durability-loss-chance: 0.25", "durability-loss-chance: 1.5");
        Files.writeString(scout, invalid, StandardCharsets.UTF_8);

        ConfigurationReloadResult result = manager.reload();

        assertFalse(result.successful());
        assertEquals(1L, manager.active().revision());
        assertTrue(result.problems().stream().anyMatch(problem ->
                problem.file().equals("classes/scout.yml")
                        && problem.path().equals("mechanics")));
    }
}
