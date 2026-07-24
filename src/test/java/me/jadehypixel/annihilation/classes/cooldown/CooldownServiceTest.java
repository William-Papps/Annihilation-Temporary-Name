package me.jadehypixel.annihilation.classes.cooldown;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CooldownServiceTest {
    private final FakeClock clock = new FakeClock();
    private final CooldownService cooldowns = new CooldownService(clock);

    @Test
    void atomicallyStartsAndExpiresUsingMonotonicTime() {
        CooldownKey grapple = playerKey("grapple", "player-a");

        assertTrue(cooldowns.tryStart(grapple, Duration.ofSeconds(10)));
        assertFalse(cooldowns.tryStart(grapple, Duration.ofSeconds(10)));
        assertEquals(Duration.ofSeconds(10), cooldowns.remaining(grapple));

        clock.advance(Duration.ofSeconds(4));
        assertEquals(Duration.ofSeconds(6), cooldowns.remaining(grapple));

        clock.advance(Duration.ofSeconds(6));
        assertTrue(cooldowns.isReady(grapple));
        assertEquals(0, cooldowns.activeCount());
    }

    @Test
    void reducesAnActiveCooldownWithoutAffectingOtherSubjects() {
        CooldownKey first = playerKey("leap", "player-a");
        CooldownKey second = playerKey("leap", "player-b");
        cooldowns.start(first, Duration.ofSeconds(40));
        cooldowns.start(second, Duration.ofSeconds(40));

        cooldowns.reduce(first, Duration.ofSeconds(8));

        assertEquals(Duration.ofSeconds(32), cooldowns.remaining(first));
        assertEquals(Duration.ofSeconds(40), cooldowns.remaining(second));
    }

    @Test
    void supportsPortalPairAndTargetImmunityScopes() {
        CooldownKey portal = new CooldownKey(
                OfficialClassIds.TRANSPORTER, "travel", CooldownScope.PORTAL_PAIR, "pair-17");
        CooldownKey immunity = new CooldownKey(
                OfficialClassIds.IMMOBILIZER, "immunity", CooldownScope.TARGET, "target-a");
        cooldowns.start(portal, Duration.ofSeconds(5));
        cooldowns.start(immunity, Duration.ofSeconds(15));

        assertEquals(1, cooldowns.clear(CooldownScope.PORTAL_PAIR, "pair-17"));
        assertTrue(cooldowns.isReady(portal));
        assertFalse(cooldowns.isReady(immunity));
    }

    @Test
    void clearsAllCooldownsOwnedByAClass() {
        cooldowns.start(playerKey("grapple", "player-a"), Duration.ofSeconds(5));
        cooldowns.start(playerKey("combat_tag", "player-a"), Duration.ofSeconds(5));
        cooldowns.start(new CooldownKey(
                OfficialClassIds.WARRIOR, "frenzy", CooldownScope.PLAYER, "player-a"),
                Duration.ofSeconds(5));

        assertEquals(2, cooldowns.clear(OfficialClassIds.SCOUT));
        assertEquals(1, cooldowns.activeCount());
    }

    @Test
    void validatesDurationsAndTreatsZeroAsImmediatelyReady() {
        CooldownKey key = playerKey("grapple", "player-a");

        assertThrows(IllegalArgumentException.class,
                () -> cooldowns.start(key, Duration.ofNanos(-1)));
        assertTrue(cooldowns.tryStart(key, Duration.ZERO));
        assertTrue(cooldowns.isReady(key));
    }

    @Test
    void exposesOnlyActivePlayerCooldownsForHeldItemPresentation() {
        cooldowns.start(playerKey("grapple", "player-a"), Duration.ofSeconds(5));
        cooldowns.start(playerKey("combat_tag", "player-a"), Duration.ofSeconds(3));
        cooldowns.start(playerKey("grapple", "player-b"), Duration.ofSeconds(9));

        assertEquals(
                java.util.Map.of(
                        "grapple", Duration.ofSeconds(5),
                        "combat_tag", Duration.ofSeconds(3)),
                cooldowns.activeFor(
                        OfficialClassIds.SCOUT, CooldownScope.PLAYER, "player-a"));
    }

    private static CooldownKey playerKey(String ability, String player) {
        return new CooldownKey(OfficialClassIds.SCOUT, ability, CooldownScope.PLAYER, player);
    }

    private static final class FakeClock implements MonotonicClock {
        private long now;

        @Override
        public long nanoTime() {
            return now;
        }

        void advance(Duration duration) {
            now += duration.toNanos();
        }
    }
}
