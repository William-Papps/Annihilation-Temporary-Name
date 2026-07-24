package me.jadehypixel.annihilation.classes.impl.builder;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import me.jadehypixel.annihilation.classes.random.ChanceRoller;
import me.jadehypixel.annihilation.classes.random.ClassRandom;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuilderResourceDropTableTest {
    private final BuilderSettings settings = BuilderSettings.from(new ClassConfig(
            OfficialClassIds.BUILDER, ignored -> null));

    @Test
    void maximumRollUsesEveryPublishedCapAndTeamColoredWool() {
        BuilderResourceDropTable.ResourceDrop drop = BuilderResourceDropTable.roll(
                new ChanceRoller(new MaximumRandom()), settings, TeamId.GREEN);

        assertEquals(10, drop.resources().size());
        for (BuilderResource resource : BuilderResource.values()) {
            Material expected = resource == BuilderResource.WOOL
                    ? Material.GREEN_WOOL : resource.material();
            BuilderResourceDropTable.ResourceStack stack = drop.resources().stream()
                    .filter(candidate -> candidate.material() == expected)
                    .findFirst()
                    .orElseThrow();
            assertEquals(resource.officialMaximum(), stack.amount());
        }
        assertTrue(drop.delayingBlock());
    }

    @Test
    void zeroRollCanProduceNoOrdinaryResourcesOrDelayingBlock() {
        BuilderResourceDropTable.ResourceDrop drop = BuilderResourceDropTable.roll(
                new ChanceRoller(new ZeroRandom()), settings, TeamId.RED);

        assertTrue(drop.resources().isEmpty());
        assertFalse(drop.delayingBlock());
    }

    private static final class MaximumRandom implements ClassRandom {
        @Override
        public double nextDouble() {
            return 0.0D;
        }

        @Override
        public int nextInt(int bound) {
            return bound - 1;
        }
    }

    private static final class ZeroRandom implements ClassRandom {
        @Override
        public double nextDouble() {
            return 0.999_999D;
        }

        @Override
        public int nextInt(int bound) {
            return 0;
        }
    }
}
