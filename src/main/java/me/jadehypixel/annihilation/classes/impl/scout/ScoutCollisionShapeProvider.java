package me.jadehypixel.annihilation.classes.impl.scout;

import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;

import java.util.Collection;

@FunctionalInterface
interface ScoutCollisionShapeProvider {
    Collection<BoundingBox> collisionBoxes(Block block);

    static ScoutCollisionShapeProvider paper() {
        return block -> toWorldCoordinates(
                block.getCollisionShape().getBoundingBoxes(),
                block.getX(),
                block.getY(),
                block.getZ());
    }

    static Collection<BoundingBox> toWorldCoordinates(
            Collection<BoundingBox> boxes,
            int blockX,
            int blockY,
            int blockZ
    ) {
        return boxes.stream()
                .map(box -> shiftedCopy(box, blockX, blockY, blockZ))
                .toList();
    }

    private static BoundingBox shiftedCopy(
            BoundingBox box,
            int blockX,
            int blockY,
            int blockZ
    ) {
        return new BoundingBox(
                box.getMinX() + blockX,
                box.getMinY() + blockY,
                box.getMinZ() + blockZ,
                box.getMaxX() + blockX,
                box.getMaxY() + blockY,
                box.getMaxZ() + blockZ);
    }
}
