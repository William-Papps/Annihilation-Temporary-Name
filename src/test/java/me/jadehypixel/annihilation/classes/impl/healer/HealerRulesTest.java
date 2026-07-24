package me.jadehypixel.annihilation.classes.impl.healer;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HealerRulesTest {
    @Test
    void selectsLowestHealthThenNearestWithStableFinalTieBreak() {
        UUID high = UUID.fromString("00000000-0000-0000-0000-000000000004");
        UUID lowFar = UUID.fromString("00000000-0000-0000-0000-000000000003");
        UUID lowNearLater = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID lowNearFirst = UUID.fromString("00000000-0000-0000-0000-000000000001");
        List<HealerTargetCandidate> candidates = List.of(
                new HealerTargetCandidate(high, 10.0D, 1.0D),
                new HealerTargetCandidate(lowFar, 4.0D, 16.0D),
                new HealerTargetCandidate(lowNearLater, 4.0D, 4.0D),
                new HealerTargetCandidate(lowNearFirst, 4.0D, 4.0D));

        assertEquals(
                List.of(lowNearFirst, lowNearLater, lowFar),
                HealerRules.selectLowestHealth(candidates, 3).stream()
                        .map(HealerTargetCandidate::playerId)
                        .toList());
    }
}
