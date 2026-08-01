package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.config.ConfigurationManager;
import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapTemplateRegistryTest {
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
    void loadsTheConfiguredImmutableSiegeTemplate() {
        ConfigurationManager configuration = new ConfigurationManager(
                directory,
                getClass().getClassLoader(),
                Logger.getAnonymousLogger());
        assertTrue(configuration.initialize().successful());

        MapTemplateRegistry registry =
                MapTemplateRegistry.from(configuration.active());
        MapTemplate template = registry.defaultTemplate();

        assertEquals("siege-1v1", template.id());
        assertEquals("Siege-1v1", template.displayName());
        assertEquals("maps/siege-1v1.zip", template.archiveResource());
        assertEquals("annihilation_siege_1v1",
                template.definition().worldName());
        assertEquals(new MapBlockPosition(-162, 72, -111),
                template.definition().requireTeam(TeamId.RED).nexus());
        assertEquals(new MapBlockPosition(0, 72, 243),
                template.definition().requireTeam(TeamId.BLUE).nexus());
        assertEquals(List.of(template), registry.available());
    }

    @Test
    void refusesDisabledOrMissingDefaultTemplates() {
        MapTemplate enabled = template("enabled", true);
        MapTemplate disabled = template("disabled", false);

        assertThrows(IllegalArgumentException.class,
                () -> new MapTemplateRegistry(
                        List.of(enabled, disabled), "disabled"));
        assertThrows(IllegalArgumentException.class,
                () -> new MapTemplateRegistry(
                        List.of(enabled), "missing"));
    }

    private static MapTemplate template(String id, boolean enabled) {
        GameMapDefinition definition = new GameMapDefinition(
                id,
                id,
                "source_" + id,
                new MapPoint(0.5D, 65.0D, 0.5D),
                List.of(MapRegion.verticalColumn(-5, 5, -5, 5)),
                255,
                List.of(new TeamMapDefinition(
                        me.jadehypixel.annihilation.team.TeamId.RED,
                        new MapPoint(0.5D, 65.0D, 0.5D),
                        new MapBlockPosition(0, 60, 0),
                        List.of(MapRegion.verticalColumn(-2, 2, -2, 2)))),
                List.of());
        return new MapTemplate(
                id, id, "maps/" + id + ".zip", definition, enabled);
    }
}
