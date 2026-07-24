package me.jadehypixel.annihilation.classes.impl.bloodmage;

import org.bukkit.Material;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.ArrayList;
import java.util.List;

final class BloodmageRules {
    private BloodmageRules() {
    }

    static boolean isDirectMelee(EntityDamageEvent.DamageCause cause) {
        return cause == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || cause == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK;
    }

    static boolean isInsideSphere(
            double x,
            double y,
            double z,
            double centerX,
            double centerY,
            double centerZ,
            double radius
    ) {
        double dx = x - centerX;
        double dy = y - centerY;
        double dz = z - centerZ;
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    static boolean isInsideTerraform(
            double x,
            double y,
            double z,
            double centerX,
            double centerY,
            double centerZ,
            double horizontalRadius,
            double verticalRadius
    ) {
        double dx = x - centerX;
        double dz = z - centerZ;
        return dx * dx + dz * dz <= horizontalRadius * horizontalRadius
                && Math.abs(y - centerY) <= verticalRadius;
    }

    static List<HorizontalOffset> terraformOffsets(int radius) {
        List<HorizontalOffset> result = new ArrayList<>();
        int radiusSquared = radius * radius;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (x * x + z * z <= radiusSquared) {
                    result.add(new HorizontalOffset(x, z));
                }
            }
        }
        return List.copyOf(result);
    }

    static Material replacement(Material original, boolean surface) {
        String name = original.name();
        if (name.endsWith("_LOG") || name.endsWith("_WOOD")
                || name.endsWith("_STEM") || name.endsWith("_HYPHAE")) {
            return Material.CRIMSON_HYPHAE;
        }
        if (name.endsWith("_LEAVES")) {
            return Material.NETHER_WART_BLOCK;
        }
        return surface ? Material.CRIMSON_NYLIUM : Material.NETHERRACK;
    }

    record HorizontalOffset(int x, int z) {
    }
}
