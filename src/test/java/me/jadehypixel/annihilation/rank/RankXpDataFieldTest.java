package me.jadehypixel.annihilation.rank;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RankXpDataFieldTest {
    @Test
    void missingFieldLoadsAsZeroWithoutCopyingLegacyCurrencies() {
        YamlConfiguration data = new YamlConfiguration();
        String path = "players." + UUID.randomUUID();
        data.set(path + ".xp", 15_000);
        data.set(path + ".rankPoints", 40_000);

        assertEquals(0L, RankXpDataField.read(data, path));
    }

    @Test
    void longRankXpRoundTripsIntoAFreshService() {
        UUID playerId = UUID.randomUUID();
        String path = "players." + playerId;
        YamlConfiguration data = new YamlConfiguration();
        DefaultRankXpService first = service();
        first.restoreRankXp(playerId, 2_000_000_000L);
        RankXpDataField.write(data, path, first.getRankXp(playerId));

        DefaultRankXpService reloaded = service();
        reloaded.restoreRankXp(playerId, RankXpDataField.read(data, path));

        assertEquals(2_000_000_000L, reloaded.getRankXp(playerId));
        assertEquals(RankDefinition.ANNIHILATOR,
                reloaded.getRankForXp(reloaded.getRankXp(playerId)));
    }

    private static DefaultRankXpService service() {
        return new DefaultRankXpService(
                new RankService(), ignored -> {
                }, ignored -> {
                }, Logger.getAnonymousLogger(), 250L);
    }
}
