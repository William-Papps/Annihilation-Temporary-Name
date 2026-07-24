package me.jadehypixel.annihilation.classes.impl.engineer;

import org.bukkit.Material;
import org.bukkit.Tag;

import java.time.Duration;
import java.util.Objects;

final class EngineerRules {
    private EngineerRules() {
    }

    static boolean withinRadius(double distanceSquared, double radius) {
        return Double.isFinite(distanceSquared)
                && distanceSquared >= 0.0D
                && Double.isFinite(radius)
                && radius >= 0.0D
                && distanceSquared <= radius * radius;
    }

    static int durationTicks(Duration duration) {
        Duration checked = Objects.requireNonNull(duration, "duration");
        if (checked.isNegative()) {
            throw new IllegalArgumentException("duration cannot be negative");
        }
        return Math.toIntExact(Math.max(1L, (checked.toMillis() + 49L) / 50L));
    }

    static Material evertoolFor(Material block) {
        Material checked = Objects.requireNonNull(block, "block");
        if (isShearMaterial(checked)) {
            return Material.SHEARS;
        }
        if (Tag.MINEABLE_PICKAXE.isTagged(checked)) {
            return Material.STONE_PICKAXE;
        }
        if (Tag.MINEABLE_AXE.isTagged(checked)) {
            return Material.STONE_AXE;
        }
        if (Tag.MINEABLE_SHOVEL.isTagged(checked)) {
            return Material.STONE_SHOVEL;
        }
        if (Tag.MINEABLE_HOE.isTagged(checked)) {
            return Material.STONE_HOE;
        }
        return Material.BLAZE_ROD;
    }

    private static boolean isShearMaterial(Material material) {
        return Tag.WOOL.isTagged(material)
                || Tag.WOOL_CARPETS.isTagged(material)
                || Tag.LEAVES.isTagged(material)
                || material == Material.COBWEB
                || material == Material.VINE
                || material == Material.GLOW_LICHEN
                || material == Material.TRIPWIRE;
    }
}
