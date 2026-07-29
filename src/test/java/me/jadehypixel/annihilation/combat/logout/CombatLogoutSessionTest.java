package me.jadehypixel.annihilation.combat.logout;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.game.rejoin.GameRejoinSession;
import me.jadehypixel.annihilation.game.rejoin.PlayerStateSnapshot;
import me.jadehypixel.annihilation.game.rejoin.RejoinOutcome;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombatLogoutSessionTest {
    private ServerMock server;
    private Player player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        World world = server.addSimpleWorld("arena");
        player = server.addPlayer("Logger");
        player.teleport(new Location(
                world, 1.5D, 65.0D, 1.5D));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void acceptedReclaimPreventsALateKill() {
        CombatLogoutSession session = session();

        assertTrue(session.beginReclaim());
        assertFalse(session.claimKill());
        assertTrue(session.cancelReclaim());
        assertTrue(session.claimKill());
        assertEquals(CombatLogoutState.KILLED, session.state());
    }

    @Test
    void acceptedKillPreventsReclaimAndExpiry() {
        CombatLogoutSession session = session();

        assertTrue(session.claimKill());
        assertFalse(session.beginReclaim());
        assertFalse(session.claimExpiry());
        assertTrue(session.resolve());
        assertEquals(CombatLogoutState.RESOLVED, session.state());
    }

    @Test
    void expiryCanOnlyClaimAnActiveBodyOnce() {
        CombatLogoutSession session = session();

        assertTrue(session.claimExpiry());
        assertFalse(session.claimExpiry());
        assertFalse(session.claimKill());
        assertEquals(
                CombatLogoutState.EXPIRED_SAFE, session.state());
    }

    private CombatLogoutSession session() {
        UUID logoutId = UUID.randomUUID();
        Instant now = Instant.now();
        GameRejoinSession rejoin = new GameRejoinSession(
                player.getUniqueId(),
                UUID.randomUUID(),
                TeamId.RED,
                OfficialClassIds.CIVILIAN,
                PlayerStateSnapshot.capture(player),
                now,
                RejoinOutcome.LOGGER_ACTIVE,
                logoutId,
                false);
        return new CombatLogoutSession(
                logoutId,
                player.getName(),
                rejoin,
                UUID.randomUUID(),
                now,
                now.plusSeconds(20));
    }
}
