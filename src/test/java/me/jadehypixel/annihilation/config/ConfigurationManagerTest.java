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
                config-version: 4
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
        Files.writeString(directory.resolve("config.yml"), "config-version: 4\n",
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
                .trim().equals("2"));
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
