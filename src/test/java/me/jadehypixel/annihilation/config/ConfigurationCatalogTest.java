package me.jadehypixel.annihilation.config;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigurationCatalogTest {
    @Test
    void catalogHasUniquePackagedResourcesAndEveryOfficialClass() throws Exception {
        List<ConfigurationFileSpec> files = ConfigurationCatalog.standardFiles();
        Set<String> paths = new HashSet<>();

        for (ConfigurationFileSpec file : files) {
            assertTrue(paths.add(file.path()), () -> "Duplicate path " + file.path());
            try (InputStream resource = getClass().getClassLoader().getResourceAsStream(file.path())) {
                assertNotNull(resource, () -> "Missing resource " + file.path());
            }
        }

        long classFiles = paths.stream().filter(path -> path.startsWith("classes/")).count();
        assertEquals(OfficialClassIds.ALL.size(), classFiles);
        OfficialClassIds.ALL.forEach(classId ->
                assertTrue(paths.contains("classes/" + classId.value() + ".yml")));
    }
}
