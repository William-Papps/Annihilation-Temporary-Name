package me.jadehypixel.annihilation.game.stats;

import me.jadehypixel.annihilation.game.instance.GameStatisticsCategory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatsApiPresenterTest {
    @Test
    void responseIsVersionedAndExplicitlyCategorized() {
        String json = new StatsApiPresenter().playerJson(
                UUID.fromString(
                        "00000000-0000-0000-0000-000000000001"),
                "Example",
                GameStatisticsCategory.HOSTED_GAME_STATS,
                PlayerStatistics.empty(),
                List.of());

        assertTrue(json.contains("\"schemaVersion\":2"));
        assertTrue(json.contains(
                "\"category\":\"HOSTED_GAME_STATS\""));
        assertTrue(json.contains("\"stats\":{"));
        assertTrue(json.contains("\"recentGames\":[]"));
        assertFalse(json.toLowerCase().contains("whitelist"));
    }

    @Test
    void categoryParserDefaultsToPublicAndRejectsUnknownValues() {
        assertEquals(
                GameStatisticsCategory.PUBLIC_GAME_STATS,
                StatsApiPresenter.parseCategory(null));
        assertEquals(
                GameStatisticsCategory.HOSTED_GAME_STATS,
                StatsApiPresenter.parseCategory("hosted"));
        assertThrows(
                IllegalArgumentException.class,
                () -> StatsApiPresenter.parseCategory("mixed"));
    }
}
