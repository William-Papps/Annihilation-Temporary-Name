package me.jadehypixel.annihilation.classes.impl.farmer;

import me.jadehypixel.annihilation.classes.random.ChanceRoller;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class FarmerDropTable {
    private static final List<Material> USEFUL_DROPS = List.of(
            Material.GHAST_TEAR,
            Material.NETHER_WART,
            Material.GOLD_ORE,
            Material.IRON_ORE,
            Material.COAL,
            Material.BOOK,
            Material.EXPERIENCE_BOTTLE,
            Material.SOUL_SAND,
            Material.GOLD_NUGGET,
            Material.IRON_HOE);
    private static final List<Material> TALL_GRASS_DROPS = List.of(
            Material.WHEAT_SEEDS,
            Material.POTATO,
            Material.CARROT);

    private FarmerDropTable() {
    }

    static List<Material> rollHarvest(
            ChanceRoller random,
            double usefulChance,
            double appleChance
    ) {
        ChanceRoller checked = Objects.requireNonNull(random, "random");
        List<Material> rewards = new ArrayList<>();
        for (Material material : USEFUL_DROPS) {
            if (checked.roll(usefulChance)) {
                rewards.add(material);
            }
        }
        if (checked.roll(appleChance)) {
            rewards.add(Material.APPLE);
        }
        return List.copyOf(rewards);
    }

    static Optional<Material> rollTallGrass(ChanceRoller random, double chance) {
        ChanceRoller checked = Objects.requireNonNull(random, "random");
        if (!checked.roll(chance)) {
            return Optional.empty();
        }
        return Optional.of(TALL_GRASS_DROPS.get(
                checked.betweenInclusive(0, TALL_GRASS_DROPS.size() - 1)));
    }

    static List<Material> usefulDrops() {
        return USEFUL_DROPS;
    }
}
