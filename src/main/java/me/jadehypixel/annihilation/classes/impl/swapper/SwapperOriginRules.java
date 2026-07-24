package me.jadehypixel.annihilation.classes.impl.swapper;

import org.bukkit.Material;
import org.bukkit.util.BoundingBox;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

final class SwapperOriginRules {
    private static final double EPSILON = 1.0E-7D;
    private static final Set<Material> DISALLOWED_FEET = EnumSet.of(
            Material.WATER,
            Material.BUBBLE_COLUMN,
            Material.LAVA,
            Material.FIRE,
            Material.SOUL_FIRE,
            Material.COBWEB,
            Material.POWDER_SNOW,
            Material.WITHER_ROSE,
            Material.SWEET_BERRY_BUSH);

    private SwapperOriginRules() {
    }

    static boolean isFullCube(Collection<BoundingBox> boxes) {
        if (boxes.size() != 1) {
            return false;
        }
        BoundingBox box = boxes.iterator().next();
        return close(box.getWidthX(), 1.0D)
                && close(box.getHeight(), 1.0D)
                && close(box.getWidthZ(), 1.0D);
    }

    static boolean isDisallowedFeet(Material material) {
        return DISALLOWED_FEET.contains(material);
    }

    static boolean isAllowedHead(Material material) {
        return material.isAir() || material == Material.WATER;
    }

    private static boolean close(double first, double second) {
        return Math.abs(first - second) <= EPSILON;
    }
}
