package me.jadehypixel.annihilation.classes.impl.lumberjack;

import org.bukkit.Material;

import java.util.Objects;

final class LumberjackAxeRules {
    private LumberjackAxeRules() {
    }

    static boolean isAxe(Material material) {
        return Objects.requireNonNull(material, "material").name().endsWith("_AXE");
    }

    static int armorDamage(Material axe, LumberjackSettings settings) {
        Objects.requireNonNull(settings, "settings");
        return switch (Objects.requireNonNull(axe, "axe")) {
            case WOODEN_AXE, GOLDEN_AXE -> settings.woodGoldDurabilityDamage();
            case STONE_AXE -> settings.stoneDurabilityDamage();
            case IRON_AXE -> settings.ironDurabilityDamage();
            case DIAMOND_AXE, NETHERITE_AXE -> settings.diamondNetheriteDurabilityDamage();
            default -> 0;
        };
    }
}
