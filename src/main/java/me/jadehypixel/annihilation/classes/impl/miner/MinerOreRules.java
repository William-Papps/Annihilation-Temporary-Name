package me.jadehypixel.annihilation.classes.impl.miner;

import me.jadehypixel.annihilation.classes.random.ChanceRoller;
import org.bukkit.Material;

import java.util.Objects;

final class MinerOreRules {
    private final MinerSettings settings;
    private final ChanceRoller chance;

    MinerOreRules(MinerSettings settings, ChanceRoller chance) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.chance = Objects.requireNonNull(chance, "chance");
    }

    MinerYield roll(boolean goldRushActive) {
        if (!goldRushActive) {
            return new MinerYield(chance.roll(settings.passiveDoubleChance()) ? 2 : 1, 0);
        }
        int primary = chance.roll(settings.goldRushTripleChance()) ? 3 : 2;
        int coal = chance.roll(settings.goldRushCoalChance()) ? 1 : 0;
        return new MinerYield(primary, coal);
    }

    static boolean isYieldEligible(Material material) {
        return switch (Objects.requireNonNull(material, "material")) {
            case COAL_ORE, DEEPSLATE_COAL_ORE,
                    IRON_ORE, DEEPSLATE_IRON_ORE,
                    GOLD_ORE, DEEPSLATE_GOLD_ORE,
                    DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE,
                    EMERALD_ORE, DEEPSLATE_EMERALD_ORE -> true;
            default -> false;
        };
    }

    static boolean isTrackedOre(Material material) {
        return isYieldEligible(material) || switch (Objects.requireNonNull(material, "material")) {
            case REDSTONE_ORE, DEEPSLATE_REDSTONE_ORE,
                    LAPIS_ORE, DEEPSLATE_LAPIS_ORE -> true;
            default -> false;
        };
    }
}
