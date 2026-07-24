package me.jadehypixel.annihilation.rank;

import me.jadehypixel.annihilation.rank.event.PlayerRankUpEvent;
import me.jadehypixel.annihilation.rank.event.PlayerRankXpChangeEvent;
import org.bukkit.event.Event;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultRankXpServiceTest {
    @Test
    void largeAwardCrossesMultipleThresholdsAndPublishesOneRankUp() {
        List<Event> events = new ArrayList<>();
        AtomicInteger saves = new AtomicInteger();
        DefaultRankXpService service = service(events, saves);
        UUID playerId = UUID.randomUUID();

        RankXpAwardResult result = service.addRankXp(
                playerId, 85_000L, RankXpAwardReason.ADMIN_ADD);

        assertEquals(0L, result.previousRankXp());
        assertEquals(85_000L, result.newRankXp());
        assertEquals(RankDefinition.NOVICE_I, result.previousRank());
        assertEquals(RankDefinition.MASTER_I, result.newRank());
        assertTrue(result.rankUp());
        assertEquals(1, saves.get());
        assertEquals(1L, events.stream().filter(PlayerRankXpChangeEvent.class::isInstance).count());
        assertEquals(1L, events.stream().filter(PlayerRankUpEvent.class::isInstance).count());
    }

    @Test
    void cancelledChangeDoesNotMutateOrPersist() {
        AtomicInteger saves = new AtomicInteger();
        DefaultRankXpService service = new DefaultRankXpService(
                new RankService(),
                event -> {
                    if (event instanceof PlayerRankXpChangeEvent change) {
                        change.setCancelled(true);
                    }
                },
                ignored -> saves.incrementAndGet(),
                Logger.getAnonymousLogger(),
                250L);
        UUID playerId = UUID.randomUUID();

        RankXpAwardResult result = service.addRankXp(
                playerId, 500L, RankXpAwardReason.PLAYER_KILL);

        assertTrue(result.cancelled());
        assertEquals(0L, service.getRankXp(playerId));
        assertEquals(0, saves.get());
    }

    @Test
    void restoreDefaultsAndAdministrativeFloorRemainNonNegative() {
        DefaultRankXpService service = service(new ArrayList<>(), new AtomicInteger());
        UUID playerId = UUID.randomUUID();

        assertEquals(0L, service.getRankXp(playerId));
        service.restoreRankXp(playerId, 20L);
        RankXpAwardResult result = service.setRankXp(
                playerId, 0L, RankXpAwardReason.ADMIN_REMOVE);

        assertEquals(0L, result.newRankXp());
        assertFalse(result.rankUp());
        assertThrows(IllegalArgumentException.class, () ->
                service.setRankXp(playerId, -1L, RankXpAwardReason.ADMIN_SET));
    }

    @Test
    void recursiveChangeFromEventListenerIsRejected() {
        UUID playerId = UUID.randomUUID();
        DefaultRankXpService[] holder = new DefaultRankXpService[1];
        holder[0] = new DefaultRankXpService(
                new RankService(),
                event -> {
                    if (event instanceof PlayerRankXpChangeEvent) {
                        assertThrows(IllegalStateException.class, () ->
                                holder[0].addRankXp(
                                        playerId, 1L, RankXpAwardReason.ACTIVE_PLAY));
                    }
                },
                ignored -> {
                },
                Logger.getAnonymousLogger(),
                250L);

        holder[0].addRankXp(playerId, 500L, RankXpAwardReason.ADMIN_ADD);

        assertEquals(500L, holder[0].getRankXp(playerId));
    }

    private static DefaultRankXpService service(
            List<Event> events, AtomicInteger saves) {
        return new DefaultRankXpService(
                new RankService(),
                events::add,
                ignored -> saves.incrementAndGet(),
                Logger.getAnonymousLogger(),
                250L);
    }
}
