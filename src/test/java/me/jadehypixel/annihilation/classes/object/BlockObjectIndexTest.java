package me.jadehypixel.annihilation.classes.object;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockObjectIndexTest {
    @Test
    void indexesObjectsByWorldAndExactBlockWithOwnerQueries() {
        BlockObjectIndex<String> index = new BlockObjectIndex<>();
        UUID world = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        BlockPosition first = new BlockPosition(world, 1, 2, 3);
        BlockPosition second = new BlockPosition(world, 4, 5, 6);
        index.put(first, owner, "portal-a");
        index.put(second, owner, "portal-b");

        assertEquals("portal-a", index.find(first).orElseThrow().value());
        assertEquals(2, index.ownedBy(owner).size());
        assertEquals(2, index.removeOwnedBy(owner));
        assertEquals(0, index.size());
    }

    @Test
    void refusesToSilentlyReplaceAnOccupiedBlock() {
        BlockObjectIndex<String> index = new BlockObjectIndex<>();
        BlockPosition position = new BlockPosition(UUID.randomUUID(), 1, 2, 3);
        index.put(position, UUID.randomUUID(), "first");

        assertThrows(IllegalStateException.class,
                () -> index.put(position, UUID.randomUUID(), "second"));
        assertTrue(index.remove(position).isPresent());
    }
}
