package me.jadehypixel.annihilation.classes.impl.miner;

import me.jadehypixel.annihilation.classes.random.ChanceRoller;
import me.jadehypixel.annihilation.classes.random.ClassRandom;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Queue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinerOreRulesTest {
    private static final MinerSettings SETTINGS = new MinerSettings(
            0.67D,
            Duration.ofSeconds(10),
            Duration.ofSeconds(60),
            0.67D,
            0.20D,
            16);

    @Test
    void passiveRollDoublesOnlyBelowTheExactSixtySevenPercentBoundary() {
        assertEquals(new MinerYield(2, 0), rules(0.669D).roll(false));
        assertEquals(new MinerYield(1, 0), rules(0.67D).roll(false));
    }

    @Test
    void goldRushAlwaysDoublesAndRollsTripleAndCoalIndependently() {
        assertEquals(new MinerYield(3, 1), rules(0.10D, 0.10D).roll(true));
        assertEquals(new MinerYield(2, 0), rules(0.80D, 0.80D).roll(true));
        assertEquals(new MinerYield(3, 0), rules(0.10D, 0.20D).roll(true));
    }

    @Test
    void yieldAndFurnaceOreSetsFollowTheSeparateOfficialRules() {
        assertTrue(MinerOreRules.isYieldEligible(Material.IRON_ORE));
        assertTrue(MinerOreRules.isYieldEligible(Material.DEEPSLATE_EMERALD_ORE));
        assertFalse(MinerOreRules.isYieldEligible(Material.REDSTONE_ORE));
        assertFalse(MinerOreRules.isYieldEligible(Material.LAPIS_ORE));
        assertTrue(MinerOreRules.isTrackedOre(Material.REDSTONE_ORE));
        assertTrue(MinerOreRules.isTrackedOre(Material.DEEPSLATE_LAPIS_ORE));
        assertFalse(MinerOreRules.isTrackedOre(Material.COPPER_ORE));
    }

    private static MinerOreRules rules(double... values) {
        return new MinerOreRules(
                SETTINGS,
                new ChanceRoller(new SequenceRandom(values)));
    }

    private static final class SequenceRandom implements ClassRandom {
        private final Queue<Double> doubles;

        private SequenceRandom(double... values) {
            doubles = new ArrayDeque<>(Arrays.stream(values).boxed().toList());
        }

        @Override
        public double nextDouble() {
            if (doubles.isEmpty()) {
                throw new AssertionError("No deterministic random value remains");
            }
            return doubles.remove();
        }

        @Override
        public int nextInt(int bound) {
            throw new AssertionError("Miner rules do not use integer randomness");
        }
    }
}
