package me.jadehypixel.annihilation.game.stats;

import me.jadehypixel.annihilation.game.instance.GameStatisticsCategory;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameStatisticsYamlTest {
    private static final UUID PLAYER =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void legacyFlatStatsMigrateOnlyIntoPublic() {
        YamlConfiguration yaml = new YamlConfiguration();
        String root = "players." + PLAYER + ".stats";
        yaml.set(root + ".kills", 2);
        yaml.set(root + ".bowKills", 3);
        yaml.set(root + ".totalKills", 5);
        yaml.set(root + ".deaths", 4);
        yaml.set(root + ".wins", 1);

        GameStatisticsYaml.LoadResult loaded =
                GameStatisticsYaml.load(yaml);
        assertTrue(loaded.problems().isEmpty());
        assertEquals(5, loaded.ledger().snapshot(
                PLAYER,
                GameStatisticsCategory.PUBLIC_GAME_STATS).totalKills());
        assertEquals(1, loaded.ledger().snapshot(
                PLAYER,
                GameStatisticsCategory.PUBLIC_GAME_STATS).gamesPlayed());
        assertEquals(PlayerStatistics.empty(),
                loaded.ledger().snapshot(
                        PLAYER,
                        GameStatisticsCategory.HOSTED_GAME_STATS));

        GameStatisticsYaml.write(yaml, loaded.ledger());
        assertFalse(yaml.isConfigurationSection(root));
        assertEquals(5, yaml.getLong("players." + PLAYER
                + ".statistics.PUBLIC_GAME_STATS.total-kills"));
        assertEquals(0, yaml.getLong("players." + PLAYER
                + ".statistics.HOSTED_GAME_STATS.total-kills"));
    }

    @Test
    void categoryAggregatesRoundTripWithoutMixing() {
        GameStatisticsLedger ledger = new GameStatisticsLedger();
        ledger.restore(
                PLAYER,
                GameStatisticsCategory.PUBLIC_GAME_STATS,
                stats(8, 0));
        ledger.restore(
                PLAYER,
                GameStatisticsCategory.HOSTED_GAME_STATS,
                stats(3, 2));
        YamlConfiguration yaml = new YamlConfiguration();

        GameStatisticsYaml.write(yaml, ledger);
        GameStatisticsYaml.LoadResult loaded =
                GameStatisticsYaml.load(yaml);

        assertEquals(8, loaded.ledger().snapshot(
                PLAYER,
                GameStatisticsCategory.PUBLIC_GAME_STATS).gamesPlayed());
        assertEquals(3, loaded.ledger().snapshot(
                PLAYER,
                GameStatisticsCategory.HOSTED_GAME_STATS).gamesPlayed());
        assertEquals(2, loaded.ledger().snapshot(
                PLAYER,
                GameStatisticsCategory.HOSTED_GAME_STATS).gamesHosted());
    }

    private static PlayerStatistics stats(long games, long hosted) {
        return new PlayerStatistics(
                games, 1, games - 1, 2, 1, 3, 2, 1,
                5, 2, 0, 1, 0, 0, 7, 4, 60, hosted);
    }
}
