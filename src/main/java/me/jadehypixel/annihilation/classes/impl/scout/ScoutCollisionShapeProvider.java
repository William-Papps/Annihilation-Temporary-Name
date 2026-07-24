package me.jadehypixel.annihilation.classes.impl.scout;

import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;

import java.util.Collection;

@FunctionalInterface
interface ScoutCollisionShapeProvider {
    Collection<BoundingBox> collisionBoxes(Block block);

    static ScoutCollisionShapeProvider paper() {
        return block -> block.getCollisionShape().getBoundingBoxes();
    }
}
