package me.jadehypixel.annihilation.classes;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClassIdTest {
    @Test
    void normalizesExternalNamesForStablePersistence() {
        ClassId id = ClassId.of("  Rift_Walker ");

        assertEquals("rift_walker", id.value());
        assertEquals("RIFT_WALKER", id.legacyName());
        assertEquals("rift_walker", id.toString());
    }

    @Test
    void rejectsNamesThatCannotBeStableKeys() {
        assertThrows(IllegalArgumentException.class, () -> ClassId.of("Robin Hood"));
        assertThrows(IllegalArgumentException.class, () -> ClassId.of("_scout"));
        assertThrows(IllegalArgumentException.class, () -> ClassId.of(""));
    }

    @Test
    void officialCatalogContainsFortyUniqueIds() {
        assertEquals(40, OfficialClassIds.ALL.size());
        assertEquals(40, new HashSet<>(OfficialClassIds.ALL).size());
    }
}
