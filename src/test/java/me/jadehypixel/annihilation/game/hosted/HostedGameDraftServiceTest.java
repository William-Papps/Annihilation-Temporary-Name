package me.jadehypixel.annihilation.game.hosted;

import me.jadehypixel.annihilation.game.instance.GameVisibility;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostedGameDraftServiceTest {
    @Test
    void keepsOneRevisionCheckedDraftPerHost() {
        MutableClock clock = new MutableClock();
        HostedGameDraftService drafts = new HostedGameDraftService(
                Duration.ofMinutes(5),
                GameVisibility.PUBLIC,
                "siege-1v1"::equals,
                clock);
        UUID hostId = UUID.randomUUID();

        HostedGameDraftService.Snapshot first = drafts.begin(hostId);
        HostedGameDraftService.Snapshot selected = drafts.selectMap(
                hostId, first.id(), first.revision(), "siege-1v1");

        assertEquals(first.id(), selected.id());
        assertEquals(first.revision() + 1L, selected.revision());
        assertTrue(selected.complete());
        assertThrows(
                HostedGameDraftService.StaleDraftException.class,
                () -> drafts.selectVisibility(
                        hostId,
                        first.id(),
                        first.revision(),
                        GameVisibility.WHITELISTED));

        HostedGameDraftService.Snapshot resumed = drafts.begin(hostId);
        assertEquals(first.id(), resumed.id());
        assertEquals(selected.revision() + 1L, resumed.revision());
        assertEquals(1, drafts.size());
    }

    @Test
    void expiresInactiveDraftsWithoutCreatingPersistentState() {
        MutableClock clock = new MutableClock();
        HostedGameDraftService drafts = new HostedGameDraftService(
                Duration.ofSeconds(30),
                GameVisibility.WHITELISTED,
                ignored -> true,
                clock);
        UUID hostId = UUID.randomUUID();
        HostedGameDraftService.Snapshot draft = drafts.begin(hostId);

        clock.advance(Duration.ofSeconds(31));

        assertEquals(1, drafts.expireInactive());
        assertTrue(drafts.current(hostId).isEmpty());
        assertThrows(
                HostedGameDraftService.StaleDraftException.class,
                () -> drafts.requireCurrent(
                        hostId, draft.id(), draft.revision()));
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        private void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            if (!ZoneOffset.UTC.equals(zone)) {
                throw new UnsupportedOperationException(
                        "Only UTC is supported by this test clock");
            }
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
