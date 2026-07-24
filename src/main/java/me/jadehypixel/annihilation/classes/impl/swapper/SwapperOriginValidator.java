package me.jadehypixel.annihilation.classes.impl.swapper;

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.util.BoundingBox;

@FunctionalInterface
interface SwapperOriginValidator {
    boolean isLegal(Player player);

    static SwapperOriginValidator paper() {
        return SwapperOriginValidator::isLegalOrigin;
    }

    private static boolean isLegalOrigin(Player player) {
        if (player.isSneaking()
                || player.isSwimming()
                || player.getPose() == Pose.SWIMMING) {
            return false;
        }

        Block feet = player.getLocation().getBlock();
        Block head = feet.getRelative(BlockFace.UP);
        Block below = feet.getRelative(BlockFace.DOWN);
        if (!SwapperOriginRules.isFullCube(
                below.getCollisionShape().getBoundingBoxes())) {
            return false;
        }
        if (!feet.getCollisionShape().getBoundingBoxes().isEmpty()
                || SwapperOriginRules.isDisallowedFeet(feet.getType())
                || !SwapperOriginRules.isAllowedHead(head.getType())) {
            return false;
        }
        if (intersectsCollidableBlock(player)
                || touchesRestrictedShape(feet)
                || touchesRestrictedShape(head)) {
            return false;
        }
        return true;
    }

    private static boolean intersectsCollidableBlock(Player player) {
        BoundingBox bounds = player.getBoundingBox();
        int minX = floor(bounds.getMinX());
        int minY = floor(bounds.getMinY());
        int minZ = floor(bounds.getMinZ());
        int maxX = floor(bounds.getMaxX() - 1.0E-7D);
        int maxY = floor(bounds.getMaxY() - 1.0E-7D);
        int maxZ = floor(bounds.getMaxZ() - 1.0E-7D);
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (player.getWorld().getBlockAt(x, y, z)
                            .getCollisionShape().overlaps(bounds)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    private static boolean touchesRestrictedShape(Block center) {
        if (isRestricted(center.getType())) {
            return true;
        }
        for (BlockFace face : new BlockFace[]{
                BlockFace.NORTH,
                BlockFace.SOUTH,
                BlockFace.EAST,
                BlockFace.WEST,
                BlockFace.UP,
                BlockFace.DOWN}) {
            if (isRestricted(center.getRelative(face).getType())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isRestricted(Material material) {
        return Tag.CHAINS.isTagged(material) || Tag.LIGHTNING_RODS.isTagged(material);
    }
}
