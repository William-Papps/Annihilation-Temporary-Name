package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;
import org.bukkit.Material;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/** Match-only crop acceleration without changing a world's random tick rate. */
public record CropGrowthSettings(
        double extraGrowthChance,
        Set<Material> crops
) {
    public CropGrowthSettings {
        if (!Double.isFinite(extraGrowthChance)
                || extraGrowthChance < 0.0D
                || extraGrowthChance > 1.0D) {
            throw new IllegalArgumentException(
                    "extraGrowthChance must be between zero and one");
        }
        crops = Set.copyOf(Objects.requireNonNull(crops, "crops"));
    }

    public static CropGrowthSettings from(
            ConfigurationSnapshot snapshot
    ) {
        ConfigurationDocument config = Objects.requireNonNull(
                snapshot, "snapshot").require("config.yml");
        Set<Material> crops = new LinkedHashSet<>();
        for (Object value : config.list(
                "farming.accelerated-crops")) {
            Material material = Material.matchMaterial(
                    String.valueOf(value));
            if (material == null || material == Material.NETHER_WART) {
                throw new IllegalArgumentException(
                        "Invalid accelerated crop " + value);
            }
            crops.add(material);
        }
        return new CropGrowthSettings(
                config.decimal(
                        "farming.extra-growth-chance"),
                crops);
    }

    public boolean accelerates(Material material) {
        return crops.contains(Objects.requireNonNull(
                material, "material"));
    }
}
