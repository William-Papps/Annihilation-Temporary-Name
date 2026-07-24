package me.jadehypixel.annihilation.classes.impl.farmer;

import me.jadehypixel.annihilation.classes.random.ChanceRoller;
import me.jadehypixel.annihilation.classes.random.ClassRandom;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FarmerRulesTest {
    @Test
    void harvestTableRollsEveryPublishedRewardIndependently() {
        List<Material> rewards = FarmerDropTable.rollHarvest(
                new ChanceRoller(new FixedRandom(0)), 1.0D, 1.0D);

        assertEquals(11, rewards.size());
        assertEquals(FarmerDropTable.usefulDrops(), rewards.subList(0, 10));
        assertEquals(Material.APPLE, rewards.getLast());
    }

    @Test
    void tallGrassChoosesOneDocumentedSeedOrRoot() {
        assertEquals(Material.POTATO, FarmerDropTable.rollTallGrass(
                new ChanceRoller(new FixedRandom(1)), 1.0D).orElseThrow());
        assertEquals(java.util.Optional.empty(), FarmerDropTable.rollTallGrass(
                new ChanceRoller(new FixedRandom(0)), 0.0D));
    }

    @Test
    void famineFloorAndSaturationBonusRespectVanillaBounds() {
        assertEquals(5, FarmerRules.famineFoodLevel(3, 5));
        assertEquals(8, FarmerRules.famineFoodLevel(8, 5));
        assertEquals(12.0F, FarmerRules.saturationAfterBonus(10.0F, 20, 2.0F));
        assertEquals(11.0F, FarmerRules.saturationAfterBonus(10.0F, 11, 2.0F));
        assertThrows(IllegalArgumentException.class,
                () -> FarmerRules.famineFoodLevel(-1, 5));
    }

    private record FixedRandom(int value) implements ClassRandom {
        @Override
        public double nextDouble() {
            return 0.0D;
        }

        @Override
        public int nextInt(int bound) {
            if (value < 0 || value >= bound) {
                throw new AssertionError("Fixed value outside requested bound");
            }
            return value;
        }
    }
}
