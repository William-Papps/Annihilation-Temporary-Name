package me.jadehypixel.annihilation.classes.impl.scout;

import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScoutCollisionShapeProviderTest {

    @Test
    void convertsPaperBlockLocalCollisionBoxesToWorldCoordinates() {
        Collection<BoundingBox> boxes =
                ScoutCollisionShapeProvider.toWorldCoordinates(
                        List.of(new BoundingBox(
                                0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D)),
                        42,
                        80,
                        -17);

        assertEquals(List.of(
                new BoundingBox(42.0D, 80.0D, -17.0D, 43.0D, 81.0D, -16.0D)),
                List.copyOf(boxes));
    }
}
