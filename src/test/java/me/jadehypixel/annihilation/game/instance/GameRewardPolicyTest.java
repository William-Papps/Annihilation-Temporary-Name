package me.jadehypixel.annihilation.game.instance;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameRewardPolicyTest {
    @Test
    void publicPolicyAwardsProgressionAndRecordsOnlyPublicStats() {
        GameRewardPolicy policy = GameRewardPolicy.forCategory(GameCategory.PUBLIC);

        assertTrue(policy.awardsRankXp());
        assertTrue(policy.awardsKitXp());
        assertTrue(policy.awardsProgression());
        assertTrue(policy.recordsPublicStats());
        assertFalse(policy.recordsHostedStats());
        assertEquals(GameStatisticsCategory.PUBLIC_GAME_STATS, policy.statisticsCategory());
    }

    @Test
    void hostedPolicyAwardsNothingPersistentAndRecordsOnlyHostedStats() {
        GameRewardPolicy policy = GameRewardPolicy.forCategory(GameCategory.HOSTED);

        assertFalse(policy.awardsRankXp());
        assertFalse(policy.awardsKitXp());
        assertFalse(policy.awardsProgression());
        assertFalse(policy.recordsPublicStats());
        assertTrue(policy.recordsHostedStats());
        assertEquals(GameStatisticsCategory.HOSTED_GAME_STATS, policy.statisticsCategory());
    }

    @Test
    void categoryIsNotInferredFromWorldOrHost() {
        assertThrows(
                IllegalArgumentException.class,
                () -> GameInstance.builder(GameCategory.PUBLIC)
                        .displayId("public-with-host")
                        .mapTemplateId("siege-1v1")
                        .worldId("hosted-looking-world")
                        .hostId(UUID.randomUUID())
                        .build());
        assertThrows(
                IllegalArgumentException.class,
                () -> GameInstance.builder(GameCategory.HOSTED)
                        .displayId("hosted-without-host")
                        .mapTemplateId("siege-1v1")
                        .worldId("public-looking-world")
                        .build());
    }
}
