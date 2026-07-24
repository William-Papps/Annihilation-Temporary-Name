package me.jadehypixel.annihilation.classes;

import me.jadehypixel.annihilation.classes.unlock.DefaultUnlock;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClassMetadataTest {
    @Test
    void copiesCollectionsAndRequiresAnAuditableSource() {
        List<String> description = new ArrayList<>(List.of("The default class."));
        List<ClassSource> sources = new ArrayList<>(List.of(
                new ClassSource("Official wiki", URI.create("https://wiki.shotbow.net/Civilian"))));

        ClassMetadata metadata = new ClassMetadata(
                OfficialClassIds.CIVILIAN,
                "Civilian",
                "minecraft:brick",
                "Adapt and craft.",
                description,
                new DefaultUnlock(),
                sources
        );
        description.clear();
        sources.clear();

        assertEquals(List.of("The default class."), metadata.description());
        assertEquals(1, metadata.sources().size());
        assertThrows(UnsupportedOperationException.class,
                () -> metadata.description().add("mutation"));
    }

    @Test
    void rejectsInvalidIconsAndMissingSources() {
        assertThrows(IllegalArgumentException.class, () -> new ClassMetadata(
                OfficialClassIds.CIVILIAN,
                "Civilian",
                "BRICK",
                "Adapt and craft.",
                List.of("The default class."),
                new DefaultUnlock(),
                List.of(ClassSource.of("Official wiki", "https://wiki.shotbow.net/Civilian"))
        ));

        assertThrows(IllegalArgumentException.class, () -> new ClassMetadata(
                OfficialClassIds.CIVILIAN,
                "Civilian",
                "minecraft:brick",
                "Adapt and craft.",
                List.of("The default class."),
                new DefaultUnlock(),
                List.of()
        ));
    }
}
