package me.jadehypixel.annihilation.classes;

import me.jadehypixel.annihilation.classes.unlock.DefaultUnlock;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassRegistryTest {
    @Test
    void preservesRegistrationOrderAndSupportsStableLookup() {
        AnnihilationClass civilian = classWithId(OfficialClassIds.CIVILIAN, "Civilian");
        AnnihilationClass miner = classWithId(OfficialClassIds.MINER, "Miner");
        ClassRegistry registry = new ClassRegistry().register(civilian).register(miner);

        assertEquals(List.of(OfficialClassIds.CIVILIAN, OfficialClassIds.MINER), registry.ids());
        assertSame(miner, registry.require(OfficialClassIds.MINER));
        assertTrue(registry.find(OfficialClassIds.SCOUT).isEmpty());
    }

    @Test
    void rejectsDuplicatesAndMutationAfterFreeze() {
        ClassRegistry registry = new ClassRegistry().register(
                classWithId(OfficialClassIds.CIVILIAN, "Civilian"));

        assertThrows(IllegalArgumentException.class, () -> registry.register(
                classWithId(OfficialClassIds.CIVILIAN, "Civilian Again")));

        registry.freeze();
        assertTrue(registry.isFrozen());
        assertThrows(IllegalStateException.class, () -> registry.register(
                classWithId(OfficialClassIds.MINER, "Miner")));
    }

    @Test
    void unknownRequiredClassFailsClearly() {
        ClassRegistry registry = new ClassRegistry();

        assertThrows(IllegalArgumentException.class,
                () -> registry.require(OfficialClassIds.WIZARD));
    }

    private static AnnihilationClass classWithId(ClassId id, String displayName) {
        ClassMetadata metadata = new ClassMetadata(
                id,
                displayName,
                "minecraft:brick",
                "Test description",
                List.of("A test class."),
                new DefaultUnlock(),
                List.of(ClassSource.of("Official wiki", "https://wiki.shotbow.net/Annihilation"))
        );
        return () -> metadata;
    }
}
